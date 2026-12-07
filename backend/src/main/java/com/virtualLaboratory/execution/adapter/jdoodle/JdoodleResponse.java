package com.virtualLaboratory.execution.adapter.jdoodle;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Response payload returned by JDoodle {@code POST /v1/execute}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JdoodleResponse(
    String output,
    Integer statusCode,
    String memory,
    String cpuTime,
    Integer compilationStatus,
    String error
) {
}
