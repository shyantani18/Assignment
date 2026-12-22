package com.talentflow.candidates.service;

import com.talentflow.candidates.domain.Candidate;
import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.Skill;
import com.talentflow.candidates.dto.CandidateResponse;
import com.talentflow.candidates.dto.CandidateSearchCriteria;
import com.talentflow.candidates.dto.CreateCandidateRequest;
import com.talentflow.candidates.dto.PagedResponse;
import com.talentflow.candidates.dto.PatchCandidateRequest;
import com.talentflow.candidates.dto.UpdateCandidateRequest;
import com.talentflow.candidates.exception.ConflictException;
import com.talentflow.candidates.exception.DuplicateResourceException;
import com.talentflow.candidates.exception.InvalidFilterException;
import com.talentflow.candidates.exception.ResourceNotFoundException;
import com.talentflow.candidates.mapper.CandidateMapper;
import com.talentflow.candidates.repository.CandidateRepository;
import com.talentflow.candidates.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    @Mock
    private CandidateRepository candidateRepository;

    @Mock
    private SkillRepository skillRepository;

    private CandidateService candidateService;

    @BeforeEach
    void setUp() {
        candidateService = new CandidateService(candidateRepository, skillRepository, new CandidateMapper());
    }

    @Test
    void createCandidatePersistsAndResolvesExistingAndNewSkills() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "Aarav Sharma",
                "Aarav.Sharma@Example.com",
                "+91-9876543210",
                "Bengaluru",
                "Senior Backend Engineer",
                7,
                CandidateStatus.SCREENING,
                CandidateSource.LINKEDIN,
                new BigDecimal("145000.00"),
                "usd",
                30,
                "https://example.com/aarav.pdf",
                "Great systems depth",
                Set.of("Java", "Kubernetes")
        );

        Skill existingJava = new Skill("Java");
        when(candidateRepository.existsByEmailIgnoreCaseAndDeletedFalse("aarav.sharma@example.com"))
                .thenReturn(false);
        when(skillRepository.findByNameIn(Set.of("java", "kubernetes")))
                .thenReturn(List.of(existingJava));
        when(skillRepository.saveAll(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(candidateRepository.save(any(Candidate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CandidateResponse response = candidateService.createCandidate(request);

        assertThat(response.email()).isEqualTo("aarav.sharma@example.com");
        assertThat(response.currency()).isEqualTo("USD");
        assertThat(response.status()).isEqualTo(CandidateStatus.SCREENING);
        assertThat(response.skills()).containsExactly("Java", "Kubernetes");
        verify(skillRepository).saveAll(any());
    }

    @Test
    void createCandidateRejectsDuplicateEmail() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "Duplicate User",
                "dup@example.com",
                null,
                "London",
                "Engineer",
                3,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Set.of()
        );

        when(candidateRepository.existsByEmailIgnoreCaseAndDeletedFalse("dup@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() -> candidateService.createCandidate(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("email");
    }

    @Test
    void getCandidateByIdThrowsWhenNotFound() {
        UUID id = UUID.randomUUID();
        when(candidateRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> candidateService.getCandidateById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCandidateThrowsConflictOnVersionMismatch() {
        UUID id = UUID.randomUUID();
        Candidate existing = sampleCandidate(id, "maya@example.com", 2L);
        when(candidateRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.of(existing));

        UpdateCandidateRequest request = new UpdateCandidateRequest(
                "Maya Patel",
                "maya@example.com",
                null,
                "San Francisco",
                "Staff Engineer",
                10,
                CandidateStatus.OFFER,
                CandidateSource.REFERRAL,
                new BigDecimal("210000.00"),
                "USD",
                15,
                null,
                null,
                Set.of(),
                1L
        );

        assertThatThrownBy(() -> candidateService.updateCandidate(id, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Expected version 1");
    }

    @Test
    void updateCandidateRejectsCollidingEmail() {
        UUID id = UUID.randomUUID();
        Candidate existing = sampleCandidate(id, "maya@example.com", 0L);
        when(candidateRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.of(existing));
        when(candidateRepository.existsByEmailIgnoreCaseAndDeletedFalseAndIdNot("taken@example.com", id))
                .thenReturn(true);

        UpdateCandidateRequest request = new UpdateCandidateRequest(
                "Maya Patel",
                "TAKEN@example.com",
                null,
                "San Francisco",
                "Staff Engineer",
                10,
                CandidateStatus.INTERVIEW,
                CandidateSource.REFERRAL,
                null,
                "USD",
                null,
                null,
                null,
                Set.of(),
                0L
        );

        assertThatThrownBy(() -> candidateService.updateCandidate(id, request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void patchCandidateUpdatesOnlyProvidedFields() {
        UUID id = UUID.randomUUID();
        Candidate existing = sampleCandidate(id, "rohan@example.com", 0L);
        existing.setNotes("Initial note");
        existing.replaceSkills(Set.of(new Skill("Java")));
        when(candidateRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.of(existing));
        when(candidateRepository.save(any(Candidate.class))).thenAnswer(inv -> inv.getArgument(0));

        PatchCandidateRequest patch = new PatchCandidateRequest(
                null, null, null, null, null, null,
                CandidateStatus.OFFER,
                null, null, null, null, null,
                "Strong final round",
                null,
                0L
        );

        CandidateResponse response = candidateService.patchCandidate(id, patch);

        assertThat(response.status()).isEqualTo(CandidateStatus.OFFER);
        assertThat(response.notes()).isEqualTo("Strong final round");
        assertThat(response.fullName()).isEqualTo("Sample Candidate");
        assertThat(response.skills()).containsExactly("Java");
    }

    @Test
    void deleteCandidatePerformsSoftDelete() {
        UUID id = UUID.randomUUID();
        Candidate existing = sampleCandidate(id, "elena@example.com", 0L);
        when(candidateRepository.findByIdAndDeletedFalse(id)).thenReturn(Optional.of(existing));

        candidateService.deleteCandidate(id);

        assertThat(existing.isDeleted()).isTrue();
        assertThat(existing.getDeletedAt()).isNotNull();
        verify(candidateRepository).save(existing);
    }

    @Test
    void restoreCandidateRestoresSoftDeletedRecord() {
        UUID id = UUID.randomUUID();
        Candidate deleted = sampleCandidate(id, "elena@example.com", 1L);
        deleted.markDeleted();
        when(candidateRepository.findById(id)).thenReturn(Optional.of(deleted));
        when(candidateRepository.existsByEmailIgnoreCaseAndDeletedFalse("elena@example.com")).thenReturn(false);
        when(candidateRepository.save(any(Candidate.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidateResponse restored = candidateService.restoreCandidate(id);

        assertThat(restored.id()).isEqualTo(id);
        assertThat(deleted.isDeleted()).isFalse();
        assertThat(deleted.getDeletedAt()).isNull();
    }

    @Test
    void searchCandidatesValidatesRangesAndSortAllowList() {
        CandidateSearchCriteria badExp = new CandidateSearchCriteria(
                null, null, null, null, null, null, 10, 5, null, null, null
        );
        assertThatThrownBy(() -> candidateService.searchCandidates(badExp, 0, 20, "createdAt", "desc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("minExperience");

        CandidateSearchCriteria badSalary = new CandidateSearchCriteria(
                null, null, null, null, null, null, null, null,
                new BigDecimal("200000"), new BigDecimal("100000"), null
        );
        assertThatThrownBy(() -> candidateService.searchCandidates(badSalary, 0, 20, "createdAt", "desc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("minSalary");

        assertThatThrownBy(() -> candidateService.searchCandidates(null, 0, 20, "passwordHash", "asc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("Invalid sortBy");

        assertThatThrownBy(() -> candidateService.searchCandidates(null, 0, 500, "createdAt", "desc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("size must be between 1 and 100");
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchCandidatesBuildsExpectedPageableAndEnvelope() {
        Candidate candidate = sampleCandidate(UUID.randomUUID(), "kabir@example.com", 0L);
        Page<Candidate> page = new PageImpl<>(List.of(candidate));
        when(candidateRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PagedResponse<CandidateResponse> response = candidateService.searchCandidates(
                null, 0, 10, "yearsOfExperience", "asc"
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(candidateRepository).findAll(any(Specification.class), pageableCaptor.capture());

        Pageable used = pageableCaptor.getValue();
        assertThat(used.getPageNumber()).isZero();
        assertThat(used.getPageSize()).isEqualTo(10);
        assertThat(used.getSort().getOrderFor("yearsOfExperience").getDirection())
                .isEqualTo(Sort.Direction.ASC);

        assertThat(response.items()).hasSize(1);
        assertThat(response.totalElements()).isEqualTo(1);
    }

    private Candidate sampleCandidate(UUID id, String email, Long version) {
        Candidate candidate = new Candidate();
        candidate.setId(id);
        candidate.setFullName("Sample Candidate");
        candidate.setEmail(email);
        candidate.setLocation("Bengaluru");
        candidate.setCurrentTitle("Software Engineer");
        candidate.setYearsOfExperience(5);
        candidate.setStatus(CandidateStatus.NEW);
        candidate.setSource(CandidateSource.LINKEDIN);
        candidate.setCurrency("USD");
        candidate.setVersion(version);
        return candidate;
    }
}
