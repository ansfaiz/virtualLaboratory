package com.virtualLaboratory.execution;

import com.virtualLaboratory.dto.submission.SubmissionRunRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunResponse;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.services.CurrentUserService;
import com.virtualLaboratory.services.SubmissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CodeExecutionServiceTest {

    @Mock
    private ProgrammingLanguageRepository languageRepository;

    @Mock
    private CodeExecutionProvider executionProvider;

    @Mock
    private CurrentUserService currentUserService;

    private ExecutionProperties properties;
    private CodeExecutionService codeExecutionService;

    @BeforeEach
    void setUp() {
        properties = new ExecutionProperties();
        properties.setProvider("custom");
        properties.setMaxCodeLength(65536);
        properties.setMaxStdinLength(16384);
        codeExecutionService = new CodeExecutionService(languageRepository, executionProvider, properties);
    }

    @Test
    void execute_delegatesToProviderWithNormalizedStdinAndLanguageMetadata() {
        ProgrammingLanguage java = activeLanguage(1L, "Java", "21", ".java");
        when(languageRepository.findById(1L)).thenReturn(Optional.of(java));
        when(executionProvider.getProviderName()).thenReturn("stub-adapter");
        when(executionProvider.execute(any())).thenReturn(new ExecutionResult(
            "Hello\n",
            "",
            0,
            true,
            42L,
            1024L,
            ExecutionStatus.COMPLETED,
            null
        ));

        SubmissionRunResponse response = codeExecutionService.execute(
            new SubmissionRunRequest("class Main {}", 1L, null)
        );

        ArgumentCaptor<ExecutionRequest> captor = ArgumentCaptor.forClass(ExecutionRequest.class);
        verify(executionProvider).execute(captor.capture());
        ExecutionRequest sent = captor.getValue();

        assertEquals(1L, sent.languageId());
        assertEquals("Java", sent.languageName());
        assertEquals("21", sent.languageVersion());
        assertEquals(".java", sent.fileExtension());
        assertEquals("class Main {}", sent.code());
        assertEquals("", sent.stdin());

        assertEquals("Hello\n", response.stdout());
        assertEquals("", response.stderr());
        assertEquals(0, response.exitCode());
        assertEquals(42L, response.executionMs());
        assertEquals(ExecutionStatus.COMPLETED, response.status());
        assertEquals(1024L, response.memoryKb());
        assertNull(response.diagnostics());
    }

    @Test
    void execute_preservesUnknownExitCodeAsNullAndNormalizesNullStreams() {
        ProgrammingLanguage python = activeLanguage(2L, "Python", "3.11", ".py");
        when(languageRepository.findById(2L)).thenReturn(Optional.of(python));
        when(executionProvider.getProviderName()).thenReturn("jdoodle-like");
        when(executionProvider.execute(any())).thenReturn(new ExecutionResult(
            null,
            null,
            null,
            false,
            null,
            null,
            ExecutionStatus.COMPLETED,
            null
        ));

        SubmissionRunResponse response = codeExecutionService.execute(
            new SubmissionRunRequest("print(1)", 2L, "1 2")
        );

        assertEquals("", response.stdout());
        assertEquals("", response.stderr());
        assertNull(response.exitCode());
        assertNull(response.executionMs());
        assertEquals(ExecutionStatus.COMPLETED, response.status());
        assertNull(response.memoryKb());
        assertNull(response.diagnostics());
    }

    @Test
    void execute_preservesFailureStatusMemoryAndDiagnostics() {
        ProgrammingLanguage java = activeLanguage(1L, "Java", "21", ".java");
        when(languageRepository.findById(1L)).thenReturn(Optional.of(java));
        when(executionProvider.getProviderName()).thenReturn("stub-adapter");
        when(executionProvider.execute(any())).thenReturn(new ExecutionResult(
            "",
            "Main.java:3: error: ';' expected\n",
            1,
            true,
            18L,
            2048L,
            ExecutionStatus.COMPILATION_ERROR,
            "javac exited with status 1"
        ));

        SubmissionRunResponse response = codeExecutionService.execute(
            new SubmissionRunRequest("class Main {}", 1L, "")
        );

        assertEquals(ExecutionStatus.COMPILATION_ERROR, response.status());
        assertEquals(2048L, response.memoryKb());
        assertEquals("javac exited with status 1", response.diagnostics());
    }

    @Test
    void execute_missingLanguage_throwsNotFoundWithoutCallingProvider() {
        when(languageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("print(1)", 99L, ""))
        );
        verifyNoInteractions(executionProvider);
    }

    @Test
    void execute_inactiveLanguage_throwsBadRequestWithoutCallingProvider() {
        ProgrammingLanguage rust = activeLanguage(3L, "Rust", "1.75", ".rs");
        rust.setActive(false);
        when(languageRepository.findById(3L)).thenReturn(Optional.of(rust));

        assertThrows(BadRequestException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("fn main() {}", 3L, ""))
        );
        verifyNoInteractions(executionProvider);
    }

    @Test
    void execute_blankCodeOrOversizedInputs_throwBadRequest() {
        assertThrows(BadRequestException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("   ", 1L, ""))
        );
        assertThrows(BadRequestException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("a".repeat(65537), 1L, ""))
        );
        assertThrows(BadRequestException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("print(1)", 1L, "x".repeat(16385)))
        );
        verifyNoInteractions(languageRepository, executionProvider);
    }

    @Test
    void execute_nullProviderResult_throwsExecutionProviderException() {
        ProgrammingLanguage python = activeLanguage(2L, "Python", "3.11", ".py");
        when(languageRepository.findById(2L)).thenReturn(Optional.of(python));
        when(executionProvider.getProviderName()).thenReturn("broken-adapter");
        when(executionProvider.execute(any())).thenReturn(null);

        assertThrows(ExecutionProviderException.class, () ->
            codeExecutionService.execute(new SubmissionRunRequest("print(1)", 2L, ""))
        );
    }

    @Test
    void submissionServiceRun_delegatesToCodeExecutionService() {
        ProgrammingLanguage python = activeLanguage(2L, "Python", "3.11", ".py");
        when(languageRepository.findById(2L)).thenReturn(Optional.of(python));
        when(executionProvider.getProviderName()).thenReturn("sandbox-stub");
        when(executionProvider.execute(any())).thenReturn(new ExecutionResult(
            "ok\n", "", 0, true, 15L, 512L, ExecutionStatus.COMPLETED, null
        ));

        when(currentUserService.requireCurrentCollegeId()).thenReturn(1L);
        SubmissionService submissionService = new SubmissionService(
            null, null, null, null, null, currentUserService, null, codeExecutionService
        );
        SubmissionRunResponse response = submissionService.run(
            new SubmissionRunRequest("print('ok')", 2L, "")
        );

        assertEquals("ok\n", response.stdout());
        assertEquals(0, response.exitCode());
        assertEquals(15L, response.executionMs());
    }

    private ProgrammingLanguage activeLanguage(Long id, String name, String version, String ext) {
        ProgrammingLanguage language = new ProgrammingLanguage();
        language.setId(id);
        language.setName(name);
        language.setVersion(version);
        language.setExtension(ext);
        language.setActive(true);
        language.setJudge0LanguageId(null);
        return language;
    }
}
