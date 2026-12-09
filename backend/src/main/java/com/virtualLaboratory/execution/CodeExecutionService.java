package com.virtualLaboratory.execution;

import com.virtualLaboratory.dto.submission.SubmissionRunRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunResponse;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Central provider-independent coordinator for Run Code requests.
 * Validates input and language eligibility, delegates execution to the active
 * {@link CodeExecutionProvider}, and normalizes the public API response.
 */
@Service
public class CodeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CodeExecutionService.class);

    private final ProgrammingLanguageRepository languageRepository;
    private final CodeExecutionProvider executionProvider;
    private final ExecutionProperties properties;

    public CodeExecutionService(ProgrammingLanguageRepository languageRepository,
                                CodeExecutionProvider executionProvider,
                                ExecutionProperties properties) {
        this.languageRepository = languageRepository;
        this.executionProvider = executionProvider;
        this.properties = properties;
    }

    /**
     * Validates the Run Code request, delegates execution to the configured provider,
     * and normalizes the provider-independent result into {@link SubmissionRunResponse}.
     */
    public SubmissionRunResponse execute(SubmissionRunRequest request) {
        validateRequest(request);

        ProgrammingLanguage language = languageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResourceNotFoundException("Language not found"));

        if (!language.isActive()) {
            throw new BadRequestException("Language is not active");
        }

        ExecutionRequest executionRequest = new ExecutionRequest(
            language.getId(),
            language.getName(),
            language.getVersion(),
            language.getExtension(),
            request.code(),
            request.stdin()
        );

        log.debug("Delegating Run Code execution for languageId={} ({}) to provider={}",
            language.getId(), language.getName(), executionProvider.getProviderName());

        ExecutionResult result = executionProvider.execute(executionRequest);
        if (result == null) {
            throw new ExecutionProviderException("Execution provider returned an empty result");
        }

        return toRunResponse(result);
    }

    private void validateRequest(SubmissionRunRequest request) {
        if (request == null) {
            throw new BadRequestException("Execution request must not be null");
        }
        if (request.languageId() == null) {
            throw new BadRequestException("Language ID is required");
        }
        if (request.code() == null || request.code().isBlank()) {
            throw new BadRequestException("Code must not be blank");
        }
        if (request.code().length() > properties.getMaxCodeLength()) {
            throw new BadRequestException(
                "Code must not exceed " + properties.getMaxCodeLength() + " characters"
            );
        }
        if (request.stdin() != null && request.stdin().length() > properties.getMaxStdinLength()) {
            throw new BadRequestException(
                "Standard input must not exceed " + properties.getMaxStdinLength() + " characters"
            );
        }
    }

    private SubmissionRunResponse toRunResponse(ExecutionResult result) {
        String stdout = result.stdout() != null ? result.stdout() : "";
        String stderr = result.stderr() != null ? result.stderr() : "";
        Integer exitCode = result.exitCodeKnown() ? result.exitCode() : null;
        return new SubmissionRunResponse(
            stdout,
            stderr,
            exitCode,
            result.executionMs(),
            result.status(),
            result.memoryKb(),
            result.diagnostics()
        );
    }
}
