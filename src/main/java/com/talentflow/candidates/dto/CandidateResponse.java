package com.talentflow.candidates.dto;

import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CandidateResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        String location,
        String currentTitle,
        Integer yearsOfExperience,
        CandidateStatus status,
        CandidateSource source,
        BigDecimal expectedSalary,
        String currency,
        Integer noticePeriodDays,
        String resumeUrl,
        String notes,
        List<String> skills,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
