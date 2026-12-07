package com.virtualLaboratory.execution;

/**
 * Provider-independent contract for executing source code.
 * Future adapters (e.g., JDoodle, Sandbox microservice) implement this interface
 * and encapsulate provider-specific transport, language mapping, and normalization.
 */
public interface CodeExecutionProvider {

    /**
     * Returns the logical identifier of this provider (e.g., "none", "jdoodle", "sandbox").
     */
    String getProviderName();

    /**
     * Executes the given request and returns a normalized, provider-independent result.
     */
    ExecutionResult execute(ExecutionRequest request);
}
