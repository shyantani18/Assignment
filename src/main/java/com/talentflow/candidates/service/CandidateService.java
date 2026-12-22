package com.talentflow.candidates.service;

import com.talentflow.candidates.domain.Candidate;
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
import com.talentflow.candidates.repository.CandidateSpecifications;
import com.talentflow.candidates.repository.SkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    // Strict allow-list prevents unindexed full-table sorts and schema field probing.
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "fullName",
            "yearsOfExperience",
            "expectedSalary",
            "status",
            "location",
            "noticePeriodDays"
    );

    private final CandidateRepository candidateRepository;
    private final SkillRepository skillRepository;
    private final CandidateMapper candidateMapper;

    public CandidateService(CandidateRepository candidateRepository,
                            SkillRepository skillRepository,
                            CandidateMapper candidateMapper) {
        this.candidateRepository = candidateRepository;
        this.skillRepository = skillRepository;
        this.candidateMapper = candidateMapper;
    }

    @Transactional
    public CandidateResponse createCandidate(CreateCandidateRequest request) {
        String normalizedEmail = candidateMapper.normalizeEmail(request.email());
        if (candidateRepository.existsByEmailIgnoreCaseAndDeletedFalse(normalizedEmail)) {
            throw new DuplicateResourceException("An active candidate with this email already exists");
        }

        Set<Skill> resolvedSkills = resolveSkills(request.skills());
        Candidate candidate = candidateMapper.toEntity(request, resolvedSkills);
        Candidate saved = candidateRepository.save(candidate);

        log.info("Created candidate id={} status={} skillsCount={}",
                saved.getId(), saved.getStatus(), saved.getSkills().size());
        return candidateMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CandidateResponse getCandidateById(UUID id) {
        Candidate candidate = findActiveCandidate(id);
        return candidateMapper.toResponse(candidate);
    }

    @Transactional
    public CandidateResponse updateCandidate(UUID id, UpdateCandidateRequest request) {
        Candidate candidate = findActiveCandidate(id);
        verifyVersion(candidate, request.version());

        String normalizedEmail = candidateMapper.normalizeEmail(request.email());
        if (candidateRepository.existsByEmailIgnoreCaseAndDeletedFalseAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("Another active candidate with this email already exists");
        }

        var previousStatus = candidate.getStatus();
        Set<Skill> resolvedSkills = resolveSkills(request.skills());
        candidateMapper.applyUpdate(candidate, request, resolvedSkills);
        Candidate saved = candidateRepository.save(candidate);

        log.info("Updated candidate id={} statusTransition={}->{}",
                saved.getId(), previousStatus, saved.getStatus());
        return candidateMapper.toResponse(saved);
    }

    @Transactional
    public CandidateResponse patchCandidate(UUID id, PatchCandidateRequest request) {
        Candidate candidate = findActiveCandidate(id);
        verifyVersion(candidate, request.version());

        var previousStatus = candidate.getStatus();

        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw new InvalidFilterException("fullName must not be blank");
            }
            candidate.setFullName(candidateMapper.trim(request.fullName()));
        }
        if (request.email() != null) {
            if (request.email().isBlank()) {
                throw new InvalidFilterException("email must not be blank");
            }
            String normalizedEmail = candidateMapper.normalizeEmail(request.email());
            if (candidateRepository.existsByEmailIgnoreCaseAndDeletedFalseAndIdNot(normalizedEmail, id)) {
                throw new DuplicateResourceException("Another active candidate with this email already exists");
            }
            candidate.setEmail(normalizedEmail);
        }
        if (request.phone() != null) {
            candidate.setPhone(candidateMapper.blankToNull(request.phone()));
        }
        if (request.location() != null) {
            if (request.location().isBlank()) {
                throw new InvalidFilterException("location must not be blank");
            }
            candidate.setLocation(candidateMapper.trim(request.location()));
        }
        if (request.currentTitle() != null) {
            if (request.currentTitle().isBlank()) {
                throw new InvalidFilterException("currentTitle must not be blank");
            }
            candidate.setCurrentTitle(candidateMapper.trim(request.currentTitle()));
        }
        if (request.yearsOfExperience() != null) {
            candidate.setYearsOfExperience(request.yearsOfExperience());
        }
        if (request.status() != null) {
            candidate.setStatus(request.status());
        }
        if (request.source() != null) {
            candidate.setSource(request.source());
        }
        if (request.expectedSalary() != null) {
            candidate.setExpectedSalary(request.expectedSalary());
        }
        if (request.currency() != null) {
            candidate.setCurrency(candidateMapper.normalizeCurrency(request.currency()));
        }
        if (request.noticePeriodDays() != null) {
            candidate.setNoticePeriodDays(request.noticePeriodDays());
        }
        if (request.resumeUrl() != null) {
            candidate.setResumeUrl(candidateMapper.blankToNull(request.resumeUrl()));
        }
        if (request.notes() != null) {
            candidate.setNotes(candidateMapper.blankToNull(request.notes()));
        }
        if (request.skills() != null) {
            candidate.replaceSkills(resolveSkills(request.skills()));
        }

        Candidate saved = candidateRepository.save(candidate);
        log.info("Patched candidate id={} statusTransition={}->{}",
                saved.getId(), previousStatus, saved.getStatus());
        return candidateMapper.toResponse(saved);
    }

    @Transactional
    public void deleteCandidate(UUID id) {
        Candidate candidate = findActiveCandidate(id);
        candidate.markDeleted();
        candidateRepository.save(candidate);
        log.info("Soft-deleted candidate id={}", id);
    }

    @Transactional
    public CandidateResponse restoreCandidate(UUID id) {
        Candidate candidate = candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found: " + id));
        if (!candidate.isDeleted()) {
            throw new ConflictException("Candidate is already active: " + id);
        }
        if (candidateRepository.existsByEmailIgnoreCaseAndDeletedFalse(candidate.getEmail())) {
            throw new DuplicateResourceException("Cannot restore candidate because another active candidate uses this email");
        }
        candidate.restore();
        Candidate saved = candidateRepository.save(candidate);
        log.info("Restored candidate id={}", id);
        return candidateMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CandidateResponse> searchCandidates(
            CandidateSearchCriteria criteria,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        validateCriteriaRanges(criteria);
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Specification<Candidate> spec = CandidateSpecifications.fromCriteria(criteria);

        Page<Candidate> result = candidateRepository.findAll(spec, pageable);
        log.debug("Searched candidates page={} size={} sortBy={} sortDir={} total={}",
                pageable.getPageNumber(), pageable.getPageSize(), sortBy, sortDir, result.getTotalElements());
        return PagedResponse.from(result.map(candidateMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public List<String> listAvailableSkills() {
        return skillRepository.findAllByOrderByDisplayNameAsc().stream()
                .map(Skill::getDisplayName)
                .toList();
    }

    private Candidate findActiveCandidate(UUID id) {
        return candidateRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found: " + id));
    }

    private void verifyVersion(Candidate candidate, Long expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(candidate.getVersion())) {
            throw new ConflictException(
                    "Candidate has been modified by another request. Expected version "
                            + expectedVersion + " but current version is " + candidate.getVersion()
            );
        }
    }

    private void validateCriteriaRanges(CandidateSearchCriteria criteria) {
        if (criteria == null) {
            return;
        }
        if (criteria.minExperience() != null && criteria.maxExperience() != null
                && criteria.minExperience() > criteria.maxExperience()) {
            throw new InvalidFilterException("minExperience cannot be greater than maxExperience");
        }
        if (criteria.minSalary() != null && criteria.maxSalary() != null
                && criteria.minSalary().compareTo(criteria.maxSalary()) > 0) {
            throw new InvalidFilterException("minSalary cannot be greater than maxSalary");
        }
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        if (page < 0) {
            throw new InvalidFilterException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidFilterException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String effectiveSortBy = (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(effectiveSortBy)) {
            throw new InvalidFilterException(
                    "Invalid sortBy field '" + effectiveSortBy + "'. Allowed values: "
                            + ALLOWED_SORT_FIELDS.stream().sorted().toList()
            );
        }
        String effectiveDir = (sortDir == null || sortDir.isBlank()) ? "desc" : sortDir.trim().toLowerCase(Locale.ROOT);
        Sort.Direction direction;
        if ("asc".equals(effectiveDir)) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equals(effectiveDir)) {
            direction = Sort.Direction.DESC;
        } else {
            throw new InvalidFilterException("Invalid sortDir '" + sortDir + "'. Allowed values: asc, desc");
        }
        return PageRequest.of(page, size, Sort.by(direction, effectiveSortBy));
    }

    private Set<Skill> resolveSkills(Set<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return new HashSet<>();
        }
        Map<String, String> normalizedToDisplay = new HashMap<>();
        for (String raw : rawSkills) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String cleaned = raw.trim().replaceAll("\\s+", " ");
            normalizedToDisplay.putIfAbsent(Skill.normalize(cleaned), cleaned);
        }
        if (normalizedToDisplay.isEmpty()) {
            return new HashSet<>();
        }

        List<Skill> existing = skillRepository.findByNameIn(normalizedToDisplay.keySet());
        Set<Skill> resolved = new HashSet<>(existing);
        Set<String> existingNames = new HashSet<>();
        for (Skill skill : existing) {
            existingNames.add(skill.getName());
        }

        List<Skill> toCreate = normalizedToDisplay.entrySet().stream()
                .filter(entry -> !existingNames.contains(entry.getKey()))
                .map(entry -> new Skill(entry.getValue()))
                .toList();

        if (!toCreate.isEmpty()) {
            resolved.addAll(skillRepository.saveAll(toCreate));
        }
        return resolved;
    }
}
