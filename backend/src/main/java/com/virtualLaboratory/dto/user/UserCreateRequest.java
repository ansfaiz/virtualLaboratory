package com.virtualLaboratory.dto.user;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 120, message = "Name must not exceed 120 characters")
    @JsonAlias("fullName")
    String name,

    @Email(message = "Valid email is required")
    @NotBlank(message = "Email is required")
    @Size(max = 190, message = "Email must not exceed 190 characters")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    String password,

    @NotNull(message = "College is required")
    Long collegeId,

    @NotNull(message = "Department is required")
    Long departmentId,

    @NotBlank(message = "Account type is required")
    @JsonAlias("role")
    String accountType,

    @Size(max = 64, message = "Roll number must not exceed 64 characters")
    String rollNumber,

    @Size(max = 64, message = "Employee ID must not exceed 64 characters")
    String employeeId,

    @Size(max = 80, message = "Designation must not exceed 80 characters")
    String designation
) {
}
