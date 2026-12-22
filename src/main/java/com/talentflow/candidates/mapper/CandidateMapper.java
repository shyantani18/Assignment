package com.talentflow.candidates.mapper;

import com.talentflow.candidates.domain.Candidate;
import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.Skill;
import com.talentflow.candidates.dto.CandidateResponse;
import com.talentflow.candidates.dto.CreateCandidateRequest;
import com.talentflow.candidates.dto.UpdateCandidateRequest;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class CandidateMapper {

    public Candidate toEntity(CreateCandidateRequest request, Set<Skill> resolvedSkills) {
        Candidate candidate = new Candidate();
        candidate.setFullName(trim(request.fullName()));
        candidate.setEmail(normalizeEmail(request.email()));
        candidate.setPhone(blankToNull(request.phone()));
        candidate.setLocation(trim(request.location()));
        candidate.setCurrentTitle(trim(request.currentTitle()));
        candidate.setYearsOfExperience(request.yearsOfExperience());
        candidate.setStatus(request.status() != null ? request.status() : CandidateStatus.NEW);
        candidate.setSource(request.source() != null ? request.source() : CandidateSource.OTHER);
        candidate.setExpectedSalary(request.expectedSalary());
        candidate.setCurrency(normalizeCurrency(request.currency()));
        candidate.setNoticePeriodDays(request.noticePeriodDays());
        candidate.setResumeUrl(blankToNull(request.resumeUrl()));
        candidate.setNotes(blankToNull(request.notes()));
        candidate.replaceSkills(resolvedSkills);
        return candidate;
    }

    public void applyUpdate(Candidate candidate, UpdateCandidateRequest request, Set<Skill> resolvedSkills) {
        candidate.setFullName(trim(request.fullName()));
        candidate.setEmail(normalizeEmail(request.email()));
        candidate.setPhone(blankToNull(request.phone()));
        candidate.setLocation(trim(request.location()));
        candidate.setCurrentTitle(trim(request.currentTitle()));
        candidate.setYearsOfExperience(request.yearsOfExperience());
        candidate.setStatus(request.status());
        candidate.setSource(request.source());
        candidate.setExpectedSalary(request.expectedSalary());
        candidate.setCurrency(normalizeCurrency(request.currency()));
        candidate.setNoticePeriodDays(request.noticePeriodDays());
        candidate.setResumeUrl(blankToNull(request.resumeUrl()));
        candidate.setNotes(blankToNull(request.notes()));
        candidate.replaceSkills(resolvedSkills);
    }

    public CandidateResponse toResponse(Candidate candidate) {
        List<String> skillNames = candidate.getSkills().stream()
                .map(Skill::getDisplayName)
                .sorted(Comparator.comparing(s -> s.toLowerCase(Locale.ROOT)))
                .toList();

        return new CandidateResponse(
                candidate.getId(),
                candidate.getFullName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getLocation(),
                candidate.getCurrentTitle(),
                candidate.getYearsOfExperience(),
                candidate.getStatus(),
                candidate.getSource(),
                candidate.getExpectedSalary(),
                candidate.getCurrency(),
                candidate.getNoticePeriodDays(),
                candidate.getResumeUrl(),
                candidate.getNotes(),
                skillNames,
                candidate.getVersion(),
                candidate.getCreatedAt(),
                candidate.getUpdatedAt()
        );
    }

    public String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "USD";
        }
        return currency.trim().toUpperCase(Locale.ROOT);
    }

    public String trim(String value) {
        return value == null ? null : value.trim();
    }

    public String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
