package com.virtualLaboratory.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;

public record UserUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "Name must not be blank") String name,
    @Pattern(regexp = ".*\\S.*", message = "Email must not be blank") @Email String email
) {
}
