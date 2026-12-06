package com.virtualLaboratory.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;

public record UserUpdateRequest(
    String name,
    @Pattern(regexp = ".*\\S.*", message = "Email must not be blank") @Email String email,
    String role,
    Long batchId
) {
}
