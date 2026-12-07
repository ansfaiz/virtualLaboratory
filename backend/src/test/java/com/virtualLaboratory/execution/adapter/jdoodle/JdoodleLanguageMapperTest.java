package com.virtualLaboratory.execution.adapter.jdoodle;

import com.virtualLaboratory.execution.ExecutionRequest;
import com.virtualLaboratory.execution.UnsupportedExecutionLanguageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JdoodleLanguageMapperTest {

    private JdoodleProperties properties;
    private JdoodleLanguageMapper mapper;

    @BeforeEach
    void setUp() {
        properties = new JdoodleProperties();
        mapper = new JdoodleLanguageMapper(properties);
    }

    @Test
    void resolve_mapsSupportedVlsLanguagesToVerifiedJdoodleSpecs() {
        assertMapping(1L, "Java", "21", ".java", "java", "5");
        assertMapping(2L, "Python", "3.12.0", ".py", "python3", "5");
        assertMapping(3L, "C++", "GCC 13.2", ".cpp", "cpp", "6");
        assertMapping(4L, "C", "GCC 13.2", ".c", "c", "6");
        assertMapping(5L, "JavaScript", "Node 20", ".js", "nodejs", "5");
    }

    @Test
    void resolve_fallsBackToFileExtensionWhenNameIsCustom() {
        ExecutionRequest request = new ExecutionRequest(
            10L, "Python 3.12 LTS Custom", "3.12", ".py", "print(1)", ""
        );
        JdoodleProperties.LanguageSpec spec = mapper.resolve(request);
        assertEquals("python3", spec.getLanguage());
        assertEquals("5", spec.getVersionIndex());
    }

    @Test
    void resolve_prefersConfiguredLanguageIdOverride() {
        properties.getLanguageIds().put(42L, new JdoodleProperties.LanguageSpec("cpp17", "1"));
        ExecutionRequest request = new ExecutionRequest(
            42L, "C++", "17", ".cpp", "int main(){}", ""
        );
        JdoodleProperties.LanguageSpec spec = mapper.resolve(request);
        assertEquals("cpp17", spec.getLanguage());
        assertEquals("1", spec.getVersionIndex());
    }

    @Test
    void resolve_unsupportedLanguage_throwsUnsupportedExecutionLanguageException() {
        ExecutionRequest request = new ExecutionRequest(
            99L, "Rust", "1.75", ".rs", "fn main() {}", ""
        );
        UnsupportedExecutionLanguageException ex = assertThrows(
            UnsupportedExecutionLanguageException.class,
            () -> mapper.resolve(request)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    private void assertMapping(Long id, String name, String version, String ext,
                               String expectedLang, String expectedVersionIndex) {
        JdoodleProperties.LanguageSpec spec = mapper.resolve(
            new ExecutionRequest(id, name, version, ext, "code", "")
        );
        assertEquals(expectedLang, spec.getLanguage());
        assertEquals(expectedVersionIndex, spec.getVersionIndex());
    }
}
