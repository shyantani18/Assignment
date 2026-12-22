package com.talentflow.candidates.dto;

import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

public record UpdateCandidateRequest(
        @NotBlank(message = "fullName is required")
        @Size(max = 150, message = "fullName must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 254, message = "email must not exceed 254 characters")
        String email,

        @Pattern(regexp = "^$|^[+]?[0-9()\\-\\s]{7,25}$", message = "phone format is invalid")
        String phone,

        @NotBlank(message = "location is required")
        @Size(max = 120, message = "location must not exceed 120 characters")
        String location,

        @NotBlank(message = "currentTitle is required")
        @Size(max = 150, message = "currentTitle must not exceed 150 characters")
        String currentTitle,

        @NotNull(message = "yearsOfExperience is required")
        @Min(value = 0, message = "yearsOfExperience must be at least 0")
        @Max(value = 60, message = "yearsOfExperience must not exceed 60")
        Integer yearsOfExperience,

        @NotNull(message = "status is required")
        CandidateStatus status,

        @NotNull(message = "source is required")
        CandidateSource source,

        @DecimalMin(value = "0.00", message = "expectedSalary must be non-negative")
        @Digits(integer = 10, fraction = 2, message = "expectedSalary must have at most 10 integer digits and 2 decimals")
        BigDecimal expectedSalary,

        @Pattern(regexp = "^[A-Za-z]{3}$", message = "currency must be a 3-letter ISO code")
        String currency,

        @Min(value = 0, message = "noticePeriodDays must be non-negative")
        @Max(value = 365, message = "noticePeriodDays must not exceed 365")
        Integer noticePeriodDays,

        @Size(max = 500, message = "resumeUrl must not exceed 500 characters")
        @SafeHttpUrl
        String resumeUrl,

        @Size(max = 5000, message = "notes must not exceed 5000 characters")
        String notes,

        @Size(max = 30, message = "a candidate can have at most 30 skills")
        Set<@NotBlank(message = "skill must not be blank")
            @Size(max = 60, message = "skill must not exceed 60 characters") String> skills,

        Long version
) {
}
