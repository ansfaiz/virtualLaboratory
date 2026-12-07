package com.virtualLaboratory.execution;

/**
 * Provider-independent code execution request.
 * Carries VLS language metadata so each adapter can resolve its own
 * provider-specific language and version mapping independently.
 */
public record ExecutionRequest(
    Long languageId,
    String languageName,
    String languageVersion,
    String fileExtension,
    String code,
    String stdin
) {
    public ExecutionRequest {
        stdin = stdin != null ? stdin : "";
    }
}
