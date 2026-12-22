package com.talentflow.candidates.dto;

import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.SkillMatchMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Search and multi-criteria filter parameters bound from query string.
 */
public record CandidateSearchCriteria(
        @Size(max = 100, message = "q must not exceed 100 characters")
        String q,

        Set<CandidateStatus> statuses,

        Set<CandidateSource> sources,

        @Size(max = 120, message = "location must not exceed 120 characters")
        String location,

        @Size(max = 15, message = "cannot filter by more than 15 skills at once")
        Set<String> skills,

        SkillMatchMode skillMatchMode,

        @Min(value = 0, message = "minExperience must be at least 0")
        @Max(value = 60, message = "minExperience must not exceed 60")
        Integer minExperience,

        @Min(value = 0, message = "maxExperience must be at least 0")
        @Max(value = 60, message = "maxExperience must not exceed 60")
        Integer maxExperience,

        @DecimalMin(value = "0.00", message = "minSalary must be non-negative")
        BigDecimal minSalary,

        @DecimalMin(value = "0.00", message = "maxSalary must be non-negative")
        BigDecimal maxSalary,

        @Min(value = 0, message = "maxNoticePeriodDays must be non-negative")
        @Max(value = 365, message = "maxNoticePeriodDays must not exceed 365")
        Integer maxNoticePeriodDays
) {
    public SkillMatchMode effectiveSkillMatchMode() {
        return skillMatchMode == null ? SkillMatchMode.ALL : skillMatchMode;
    }
}
