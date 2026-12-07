package com.virtualLaboratory.execution.adapter.jdoodle;

import com.virtualLaboratory.execution.ExecutionProviderException;
import com.virtualLaboratory.execution.ExecutionRequest;
import com.virtualLaboratory.execution.ExecutionResult;
import com.virtualLaboratory.execution.ExecutionStatus;
import com.virtualLaboratory.execution.ExecutionTimeoutException;
import com.virtualLaboratory.execution.ExecutionUnavailableException;
import com.virtualLaboratory.execution.UnsupportedExecutionLanguageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JdoodleExecutionProviderTest {

    private static final String TEST_CLIENT_ID = "mock-client-id";
    private static final String TEST_CLIENT_SECRET = "mock-client-secret";
    private static final String EXECUTE_URL = "https://api.jdoodle.com/v1/execute";

    private JdoodleProperties properties;
    private MockRestServiceServer server;
    private JdoodleExecutionProvider provider;

    @BeforeEach
    void setUp() {
        properties = new JdoodleProperties();
        properties.setBaseUrl("https://api.jdoodle.com/v1");
        properties.setClientId(TEST_CLIENT_ID);
        properties.setClientSecret(TEST_CLIENT_SECRET);

        RestClient.Builder builder = RestClient.builder().baseUrl(properties.getBaseUrl());
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new JdoodleExecutionProvider(
            builder.build(),
            properties,
            new JdoodleLanguageMapper(properties)
        );
    }

    @Test
    void execute_successfulResponse_normalizesOutputMetricsAndUnknownExitCode() {
        server.expect(requestTo(EXECUTE_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.clientId").value(TEST_CLIENT_ID))
            .andExpect(jsonPath("$.clientSecret").value(TEST_CLIENT_SECRET))
            .andExpect(jsonPath("$.script").value("print(sum(map(int, input().split())))"))
            .andExpect(jsonPath("$.stdin").value("2 3 4"))
            .andExpect(jsonPath("$.language").value("python3"))
            .andExpect(jsonPath("$.versionIndex").value("5"))
            .andRespond(withSuccess(
                """
                {"output":"9\\n","statusCode":200,"memory":"7768","cpuTime":"0.02"}
                """,
                MediaType.APPLICATION_JSON
            ));

        ExecutionResult result = provider.execute(new ExecutionRequest(
            1L, "Python", "3.11", ".py", "print(sum(map(int, input().split())))", "2 3 4"
        ));

        server.verify();
        assertEquals("jdoodle", provider.getProviderName());
        assertEquals("9\n", result.stdout());
        assertNull(result.stderr());
        assertNull(result.exitCode());
        assertFalse(result.exitCodeKnown());
        assertEquals(20L, result.executionMs());
        assertEquals(7768L, result.memoryKb());
        assertEquals(ExecutionStatus.COMPLETED, result.status());
    }

    @Test
    void execute_compilationErrorOutput_preservesOutputAndDoesNotInventExitCodeZero() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withSuccess(
                """
                {"output":"Main.java:1: error: ';' expected\\n","statusCode":200,"memory":null,"cpuTime":null,"compilationStatus":1}
                """,
                MediaType.APPLICATION_JSON
            ));

        ExecutionResult result = provider.execute(new ExecutionRequest(
            2L, "Java", "21", ".java", "class Main { void f() { int x = 1 } }", ""
        ));

        server.verify();
        assertEquals("Main.java:1: error: ';' expected\n", result.stdout());
        assertNull(result.stderr());
        assertNull(result.exitCode());
        assertFalse(result.exitCodeKnown());
        assertNull(result.executionMs());
        assertEquals(ExecutionStatus.COMPILATION_ERROR, result.status());
    }

    @Test
    void execute_missingCredentials_failsBeforeHttpCall() {
        properties.setClientId("");
        properties.setClientSecret("");

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_unsupportedLanguage_throwsBadRequestBeforeHttpCall() {
        UnsupportedExecutionLanguageException ex = assertThrows(
            UnsupportedExecutionLanguageException.class,
            () -> provider.execute(new ExecutionRequest(9L, "Haskell", "9.4", ".hs", "main = putStrLn \"hi\"", ""))
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_unauthorized401_throwsSanitized503WithoutLeakingCredentials() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"Unauthorized Request\",\"statusCode\":401}"));

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertFalse(ex.getMessage().contains(TEST_CLIENT_ID));
        assertFalse(ex.getMessage().contains(TEST_CLIENT_SECRET));
        server.verify();
    }

    @Test
    void execute_rateLimit429_throws503() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"Daily limit reached\",\"statusCode\":429}"));

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_badRequest400_throws502() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"Invalid language\"}"));

        ExecutionProviderException ex = assertThrows(
            ExecutionProviderException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_serverError500_throws503() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withServerError());

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_malformedJsonResponse_throws502() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withSuccess("not-valid-json", MediaType.APPLICATION_JSON));

        ExecutionProviderException ex = assertThrows(
            ExecutionProviderException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_emptyJsonObjectResponse_throws502() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        ExecutionProviderException ex = assertThrows(
            ExecutionProviderException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_timeout_throws504() {
        server.expect(requestTo(EXECUTE_URL))
            .andExpect(content().string(containsString("python3")))
            .andRespond(request -> {
                throw new ResourceAccessException("I/O timeout", new SocketTimeoutException("Read timed out"));
            });

        ExecutionTimeoutException ex = assertThrows(
            ExecutionTimeoutException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getStatus());
        server.verify();
    }

    @Test
    void execute_connectionFailure_throws503() {
        server.expect(requestTo(EXECUTE_URL))
            .andRespond(request -> {
                throw new ResourceAccessException("Connection refused", new ConnectException("Connection refused"));
            });

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(samplePythonRequest())
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        server.verify();
    }

    private ExecutionRequest samplePythonRequest() {
        return new ExecutionRequest(1L, "Python", "3.11", ".py", "print(1)", "");
    }
}
