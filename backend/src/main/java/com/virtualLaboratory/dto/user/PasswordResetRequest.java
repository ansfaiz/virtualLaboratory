package com.virtualLaboratory.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
    @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String newPassword
) {
}
