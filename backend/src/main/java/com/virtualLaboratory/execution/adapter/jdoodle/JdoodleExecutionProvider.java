package com.virtualLaboratory.execution.adapter.jdoodle;

import com.virtualLaboratory.execution.CodeExecutionProvider;
import com.virtualLaboratory.execution.ExecutionProviderException;
import com.virtualLaboratory.execution.ExecutionRequest;
import com.virtualLaboratory.execution.ExecutionResult;
import com.virtualLaboratory.execution.ExecutionStatus;
import com.virtualLaboratory.execution.ExecutionTimeoutException;
import com.virtualLaboratory.execution.ExecutionUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;

/**
 * {@link CodeExecutionProvider} adapter backed by the JDoodle Compiler API v1.
 * Activated only when {@code app.execution.provider=jdoodle}.
 */
@Component
@ConditionalOnProperty(name = "app.execution.provider", havingValue = "jdoodle")
public class JdoodleExecutionProvider implements CodeExecutionProvider {

    private static final Logger log = LoggerFactory.getLogger(JdoodleExecutionProvider.class);
    private static final String EXECUTE_PATH = "/execute";

    private final RestClient restClient;
    private final JdoodleProperties properties;
    private final JdoodleLanguageMapper languageMapper;

    public JdoodleExecutionProvider(@Qualifier("jdoodleRestClient") RestClient restClient,
                                    JdoodleProperties properties,
                                    JdoodleLanguageMapper languageMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.languageMapper = languageMapper;
    }

    @Override
    public String getProviderName() {
        return "jdoodle";
    }

    @Override
    public ExecutionResult execute(ExecutionRequest request) {
        if (isBlank(properties.getClientId()) || isBlank(properties.getClientSecret())) {
            throw new ExecutionUnavailableException(
                "JDoodle execution provider is not configured with credentials"
            );
        }

        JdoodleProperties.LanguageSpec spec = languageMapper.resolve(request);

        JdoodleRequest payload = new JdoodleRequest(
            properties.getClientId(),
            properties.getClientSecret(),
            request.code(),
            request.stdin(),
            spec.getLanguage(),
            spec.getVersionIndex()
        );

        JdoodleResponse response;
        try {
            response = restClient.post()
                .uri(EXECUTE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(JdoodleResponse.class);
        } catch (RestClientResponseException ex) {
            throw mapHttpStatusFailure(ex.getStatusCode().value(), ex);
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                log.warn("JDoodle execution request timed out");
                throw new ExecutionTimeoutException("Code execution timed out", ex);
            }
            log.warn("Unable to reach JDoodle execution service: {}", ex.getClass().getSimpleName());
            throw new ExecutionUnavailableException("Unable to reach code execution provider", ex);
        } catch (RestClientException ex) {
            log.warn("Invalid or unreadable response from JDoodle: {}", ex.getClass().getSimpleName());
            throw new ExecutionProviderException("Malformed response received from code execution provider", ex);
        }

        return normalizeResponse(response);
    }

    private ExecutionResult normalizeResponse(JdoodleResponse response) {
        if (response == null) {
            throw new ExecutionProviderException("Execution provider returned an empty response");
        }
        if (response.error() != null && !response.error().isBlank()) {
            int code = response.statusCode() != null ? response.statusCode() : 502;
            throw mapBodyError(code);
        }
        if (response.statusCode() != null && response.statusCode() != 200) {
            throw mapBodyError(response.statusCode());
        }
        if (response.output() == null && response.statusCode() == null && response.compilationStatus() == null) {
            throw new ExecutionProviderException("Malformed response received from code execution provider");
        }

        String combinedOutput = response.output() != null ? response.output() : "";
        Long cpuTimeMs = parseCpuTimeMs(response.cpuTime());
        Long memoryKb = parseMemoryKb(response.memory());
        ExecutionStatus status = Integer.valueOf(1).equals(response.compilationStatus())
            ? ExecutionStatus.COMPILATION_ERROR
            : ExecutionStatus.COMPLETED;

        // JDoodle returns combined output (no separate stderr) and API statusCode (not process exit code).
        return new ExecutionResult(
            combinedOutput,
            null,
            null,
            false,
            cpuTimeMs,
            memoryKb,
            status,
            null
        );
    }

    private RuntimeException mapHttpStatusFailure(int httpStatus, RestClientResponseException ex) {
        log.warn("JDoodle API returned HTTP status {}", httpStatus);
        if (httpStatus == 401 || httpStatus == 403) {
            return new ExecutionUnavailableException("Code execution provider authentication failed", ex);
        }
        if (httpStatus == 429) {
            return new ExecutionUnavailableException(
                "Code execution quota or rate limit exceeded; please try again later", ex
            );
        }
        if (httpStatus == 400) {
            return new ExecutionProviderException("Execution request was rejected by the provider", ex);
        }
        if (httpStatus >= 500) {
            return new ExecutionUnavailableException("Code execution provider is temporarily unavailable", ex);
        }
        return new ExecutionProviderException("Code execution provider returned an unexpected error", ex);
    }

    private RuntimeException mapBodyError(int statusCode) {
        log.warn("JDoodle API body indicated error with statusCode={}", statusCode);
        if (statusCode == 401 || statusCode == 403) {
            return new ExecutionUnavailableException("Code execution provider authentication failed");
        }
        if (statusCode == 429) {
            return new ExecutionUnavailableException(
                "Code execution quota or rate limit exceeded; please try again later"
            );
        }
        if (statusCode == 400) {
            return new ExecutionProviderException("Execution request was rejected by the provider");
        }
        if (statusCode >= 500) {
            return new ExecutionUnavailableException("Code execution provider is temporarily unavailable");
        }
        return new ExecutionProviderException("Code execution provider returned an error");
    }

    private static boolean isTimeout(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static Long parseCpuTimeMs(String cpuTime) {
        if (isBlank(cpuTime)) {
            return null;
        }
        try {
            double seconds = Double.parseDouble(cpuTime.trim());
            if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) {
                return null;
            }
            return Math.round(seconds * 1000.0);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long parseMemoryKb(String memory) {
        if (isBlank(memory)) {
            return null;
        }
        try {
            long kb = Long.parseLong(memory.trim());
            return kb >= 0 ? kb : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
