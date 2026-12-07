package com.virtualLaboratory.execution.adapter;

import com.virtualLaboratory.execution.CodeExecutionProvider;
import com.virtualLaboratory.execution.ExecutionProperties;
import com.virtualLaboratory.execution.ExecutionRequest;
import com.virtualLaboratory.execution.ExecutionResult;
import com.virtualLaboratory.execution.ExecutionUnavailableException;

/**
 * Fallback {@link CodeExecutionProvider} used when no concrete execution adapter
 * (such as JDoodle or Sandbox) is registered for the configured provider.
 */
public class UnavailableExecutionProvider implements CodeExecutionProvider {

    private final ExecutionProperties properties;

    public UnavailableExecutionProvider(ExecutionProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getProviderName() {
        return "none";
    }

    @Override
    public ExecutionResult execute(ExecutionRequest request) {
        String configured = properties.getProvider();
        if (configured == null || configured.isBlank() || "none".equalsIgnoreCase(configured.trim())) {
            throw new ExecutionUnavailableException(
                "Code execution is unavailable: no execution provider is configured"
            );
        }
        throw new ExecutionUnavailableException(
            "Configured execution provider '" + configured.trim() + "' is not available"
        );
    }
}
