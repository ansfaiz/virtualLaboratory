package com.virtualLaboratory.dto.college;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CollegeRegisterRequest(
    @NotBlank(message = "College name is required")
    @Size(max = 180, message = "College name must not exceed 180 characters")
    String collegeName,

    @NotBlank(message = "College code is required")
    @Size(max = 64, message = "College code must not exceed 64 characters")
    String collegeCode,

    @NotBlank(message = "Official email is required")
    @Email(message = "Official email must be valid")
    @Size(max = 190, message = "Official email must not exceed 190 characters")
    String officialEmail,

    @Size(max = 255, message = "Website URL must not exceed 255 characters")
    String websiteUrl,

    @Size(max = 400, message = "Address must not exceed 400 characters")
    String address,

    @NotBlank(message = "Applicant name is required")
    @Size(max = 120, message = "Applicant name must not exceed 120 characters")
    String applicantName,

    @NotBlank(message = "Applicant email is required")
    @Email(message = "Applicant email must be valid")
    @Size(max = 190, message = "Applicant email must not exceed 190 characters")
    String applicantEmail,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    String applicantPassword,

    @Size(max = 80, message = "Designation must not exceed 80 characters")
    String applicantDesignation,

    @Size(max = 30, message = "Phone must not exceed 30 characters")
    String applicantPhone
) {
    public CollegeRegisterRequest {
        collegeName = trim(collegeName);
        collegeCode = trim(collegeCode);
        officialEmail = trim(officialEmail);
        websiteUrl = trim(websiteUrl);
        address = trim(address);
        applicantName = trim(applicantName);
        applicantEmail = trim(applicantEmail);
        applicantDesignation = trim(applicantDesignation);
        applicantPhone = trim(applicantPhone);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
