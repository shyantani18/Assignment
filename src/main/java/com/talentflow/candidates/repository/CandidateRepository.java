package com.talentflow.candidates.repository;

import com.talentflow.candidates.domain.Candidate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface CandidateRepository extends JpaRepository<Candidate, UUID>, JpaSpecificationExecutor<Candidate> {

    @EntityGraph(attributePaths = "skills")
    Optional<Candidate> findByIdAndDeletedFalse(UUID id);

    Optional<Candidate> findById(UUID id);

    boolean existsByEmailIgnoreCaseAndDeletedFalse(String email);

    boolean existsByEmailIgnoreCaseAndDeletedFalseAndIdNot(String email, UUID id);

    // Skills are loaded via @BatchSize(25) so SQL LIMIT/OFFSET pagination stays in PostgreSQL
    // instead of triggering Hibernate's in-memory collection-fetch pagination (HHH90003004).
    @Override
    Page<Candidate> findAll(Specification<Candidate> spec, Pageable pageable);
}
