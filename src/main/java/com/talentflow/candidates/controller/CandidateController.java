package com.talentflow.candidates.controller;

import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.SkillMatchMode;
import com.talentflow.candidates.dto.CandidateResponse;
import com.talentflow.candidates.dto.CandidateSearchCriteria;
import com.talentflow.candidates.dto.CreateCandidateRequest;
import com.talentflow.candidates.dto.PagedResponse;
import com.talentflow.candidates.dto.PatchCandidateRequest;
import com.talentflow.candidates.dto.UpdateCandidateRequest;
import com.talentflow.candidates.service.CandidateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/candidates")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PostMapping
    public ResponseEntity<CandidateResponse> createCandidate(
            @Valid @RequestBody CreateCandidateRequest request
    ) {
        CandidateResponse created = candidateService.createCandidate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CandidateResponse> getCandidateById(@PathVariable UUID id) {
        return ResponseEntity.ok(candidateService.getCandidateById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CandidateResponse> updateCandidate(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCandidateRequest request
    ) {
        return ResponseEntity.ok(candidateService.updateCandidate(id, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<CandidateResponse> patchCandidate(
            @PathVariable UUID id,
            @Valid @RequestBody PatchCandidateRequest request
    ) {
        return ResponseEntity.ok(candidateService.patchCandidate(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCandidate(@PathVariable UUID id) {
        candidateService.deleteCandidate(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<CandidateResponse> restoreCandidate(@PathVariable UUID id) {
        return ResponseEntity.ok(candidateService.restoreCandidate(id));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<CandidateResponse>> searchCandidates(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(name = "status", required = false) Set<CandidateStatus> statuses,
            @RequestParam(name = "source", required = false) Set<CandidateSource> sources,
            @RequestParam(required = false) @Size(max = 120) String location,
            @RequestParam(name = "skill", required = false) @Size(max = 15) Set<String> skills,
            @RequestParam(required = false, defaultValue = "ALL") SkillMatchMode skillMatchMode,
            @RequestParam(required = false) @Min(0) @Max(60) Integer minExperience,
            @RequestParam(required = false) @Min(0) @Max(60) Integer maxExperience,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal minSalary,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal maxSalary,
            @RequestParam(required = false) @Min(0) @Max(365) Integer maxNoticePeriodDays,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        CandidateSearchCriteria criteria = new CandidateSearchCriteria(
                q,
                statuses,
                sources,
                location,
                skills,
                skillMatchMode,
                minExperience,
                maxExperience,
                minSalary,
                maxSalary,
                maxNoticePeriodDays
        );
        return ResponseEntity.ok(candidateService.searchCandidates(criteria, page, size, sortBy, sortDir));
    }

    @GetMapping("/skills")
    public ResponseEntity<List<String>> listSkills() {
        return ResponseEntity.ok(candidateService.listAvailableSkills());
    }
}
