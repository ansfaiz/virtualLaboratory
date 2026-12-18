package com.virtualLaboratory.dto.dean;

import jakarta.validation.constraints.Size;

public record CoordinatorRevokeRequest(
    @Size(max = 300, message = "Revoke reason must not exceed 300 characters")
    String reason
) {
}
