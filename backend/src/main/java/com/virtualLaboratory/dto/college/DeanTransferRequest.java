package com.virtualLaboratory.dto.college;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record DeanTransferRequest(
    Long existingUserId,
    @Size(max = 120, message = "Name must not exceed 120 characters")
    String fullName,
    @Email(message = "Email must be valid")
    @Size(max = 190, message = "Email must not exceed 190 characters")
    String email,
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    String password,
    @Size(max = 80, message = "Designation must not exceed 80 characters")
    String designation
) {
}
