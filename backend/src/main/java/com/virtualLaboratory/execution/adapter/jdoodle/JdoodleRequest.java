package com.virtualLaboratory.execution.adapter.jdoodle;

/**
 * Request payload for JDoodle {@code POST /v1/execute}.
 */
public record JdoodleRequest(
    String clientId,
    String clientSecret,
    String script,
    String stdin,
    String language,
    String versionIndex
) {
}
