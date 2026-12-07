package com.virtualLaboratory.execution;

import com.virtualLaboratory.execution.adapter.UnavailableExecutionProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnavailableExecutionProviderTest {

    private final ExecutionRequest sampleRequest = new ExecutionRequest(
        1L, "Python", "3.11", ".py", "print(1)", ""
    );

    @Test
    void defaultNoneProvider_failsGracefullyWith503() {
        ExecutionProperties properties = new ExecutionProperties();
        UnavailableExecutionProvider provider = new UnavailableExecutionProvider(properties);

        assertEquals("none", provider.getProviderName());
        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(sampleRequest)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertTrue(ex.getMessage().contains("no execution provider is configured"));
    }

    @Test
    void unimplementedConfiguredProvider_failsGracefullyWithProviderNameInMessage() {
        ExecutionProperties properties = new ExecutionProperties();
        properties.setProvider("jdoodle");
        UnavailableExecutionProvider provider = new UnavailableExecutionProvider(properties);

        ExecutionUnavailableException ex = assertThrows(
            ExecutionUnavailableException.class,
            () -> provider.execute(sampleRequest)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertTrue(ex.getMessage().contains("jdoodle"));
    }
}
