package com.talentflow.candidates.mapper;

import com.talentflow.candidates.domain.Candidate;
import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.Skill;
import com.talentflow.candidates.dto.CandidateResponse;
import com.talentflow.candidates.dto.CreateCandidateRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateMapperTest {

    private final CandidateMapper mapper = new CandidateMapper();

    @Test
    void toEntityNormalizesFieldsAndAppliesDefaults() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "  Aarav Sharma  ",
                "  Aarav.SHARMA@Example.com ",
                "   ",
                "  Bengaluru ",
                "  Senior Backend Engineer ",
                7,
                null,
                null,
                new BigDecimal("145000.00"),
                "inr",
                30,
                "   ",
                "  Strong systems background  ",
                Set.of("Java", "PostgreSQL")
        );

        Set<Skill> skills = Set.of(new Skill("PostgreSQL"), new Skill("Java"));
        Candidate entity = mapper.toEntity(request, skills);

        assertThat(entity.getId()).isNotNull();
        assertThat(entity.getFullName()).isEqualTo("Aarav Sharma");
        assertThat(entity.getEmail()).isEqualTo("aarav.sharma@example.com");
        assertThat(entity.getPhone()).isNull();
        assertThat(entity.getLocation()).isEqualTo("Bengaluru");
        assertThat(entity.getCurrentTitle()).isEqualTo("Senior Backend Engineer");
        assertThat(entity.getStatus()).isEqualTo(CandidateStatus.NEW);
        assertThat(entity.getSource()).isEqualTo(CandidateSource.OTHER);
        assertThat(entity.getCurrency()).isEqualTo("INR");
        assertThat(entity.getResumeUrl()).isNull();
        assertThat(entity.getNotes()).isEqualTo("Strong systems background");
    }

    @Test
    void toResponseSortsSkillsCaseInsensitively() {
        Candidate candidate = new Candidate();
        candidate.setFullName("Maya Patel");
        candidate.setEmail("maya@example.com");
        candidate.setLocation("San Francisco");
        candidate.setCurrentTitle("Staff Engineer");
        candidate.setYearsOfExperience(10);
        candidate.setCurrency("USD");
        candidate.replaceSkills(Set.of(new Skill("Spring Boot"), new Skill("aws"), new Skill("Java")));

        CandidateResponse response = mapper.toResponse(candidate);

        assertThat(response.skills()).containsExactly("aws", "Java", "Spring Boot");
    }

    @Test
    void normalizeCurrencyDefaultsToUsdWhenBlank() {
        assertThat(mapper.normalizeCurrency(null)).isEqualTo("USD");
        assertThat(mapper.normalizeCurrency("   ")).isEqualTo("USD");
        assertThat(mapper.normalizeCurrency("eur")).isEqualTo("EUR");
    }
}
