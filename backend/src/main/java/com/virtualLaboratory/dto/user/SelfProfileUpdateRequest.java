package com.virtualLaboratory.dto.user;

import jakarta.validation.constraints.Email;

public record SelfProfileUpdateRequest(
    String name,
    @Email String email
) {
}
