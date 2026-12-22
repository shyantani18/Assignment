package com.talentflow.candidates.repository;

import com.talentflow.candidates.domain.Candidate;
import com.talentflow.candidates.domain.Skill;
import com.talentflow.candidates.domain.SkillMatchMode;
import com.talentflow.candidates.dto.CandidateSearchCriteria;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Composable JPA Criteria API specifications for dynamic candidate search and filtering.
 * Uses EXISTS subqueries for skill filters so pagination counts stay exact without duplicate rows.
 */
public final class CandidateSpecifications {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private CandidateSpecifications() {
    }

    public static Specification<Candidate> fromCriteria(CandidateSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Always exclude soft-deleted candidates
            predicates.add(cb.isFalse(root.get("deleted")));

            if (criteria == null) {
                return cb.and(predicates.toArray(Predicate[]::new));
            }

            if (hasText(criteria.q())) {
                String pattern = "%" + escapeLike(criteria.q().trim().toLowerCase(Locale.ROOT)) + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("fullName")), pattern, LIKE_ESCAPE_CHAR);
                Predicate emailMatch = cb.like(cb.lower(root.get("email")), pattern, LIKE_ESCAPE_CHAR);
                Predicate titleMatch = cb.like(cb.lower(root.get("currentTitle")), pattern, LIKE_ESCAPE_CHAR);
                Predicate locationMatch = cb.like(cb.lower(root.get("location")), pattern, LIKE_ESCAPE_CHAR);
                predicates.add(cb.or(nameMatch, emailMatch, titleMatch, locationMatch));
            }

            if (criteria.statuses() != null && !criteria.statuses().isEmpty()) {
                predicates.add(root.get("status").in(criteria.statuses()));
            }

            if (criteria.sources() != null && !criteria.sources().isEmpty()) {
                predicates.add(root.get("source").in(criteria.sources()));
            }

            if (hasText(criteria.location())) {
                String locPattern = "%" + escapeLike(criteria.location().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.like(cb.lower(root.get("location")), locPattern, LIKE_ESCAPE_CHAR));
            }

            if (criteria.minExperience() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("yearsOfExperience"), criteria.minExperience()));
            }

            if (criteria.maxExperience() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("yearsOfExperience"), criteria.maxExperience()));
            }

            if (criteria.minSalary() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("expectedSalary"), criteria.minSalary()));
            }

            if (criteria.maxSalary() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expectedSalary"), criteria.maxSalary()));
            }

            if (criteria.maxNoticePeriodDays() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("noticePeriodDays"), criteria.maxNoticePeriodDays()));
            }

            Set<String> normalizedSkills = normalizeSkills(criteria.skills());
            if (!normalizedSkills.isEmpty()) {
                if (criteria.effectiveSkillMatchMode() == SkillMatchMode.ANY) {
                    Subquery<Integer> subquery = query.subquery(Integer.class);
                    Root<Candidate> subRoot = subquery.from(Candidate.class);
                    Join<Candidate, Skill> skillJoin = subRoot.join("skills");
                    subquery.select(cb.literal(1))
                            .where(
                                    cb.equal(subRoot.get("id"), root.get("id")),
                                    skillJoin.get("name").in(normalizedSkills)
                            );
                    predicates.add(cb.exists(subquery));
                } else {
                    // ALL mode: candidate must possess every requested skill
                    for (String skillName : normalizedSkills) {
                        Subquery<Integer> subquery = query.subquery(Integer.class);
                        Root<Candidate> subRoot = subquery.from(Candidate.class);
                        Join<Candidate, Skill> skillJoin = subRoot.join("skills");
                        subquery.select(cb.literal(1))
                                .where(
                                        cb.equal(subRoot.get("id"), root.get("id")),
                                        cb.equal(skillJoin.get("name"), skillName)
                                );
                        predicates.add(cb.exists(subquery));
                    }
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Escapes SQL LIKE wildcards so user input like "50%" or "foo_bar" is treated literally.
     */
    public static String escapeLike(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static Set<String> normalizeSkills(Set<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return Set.of();
        }
        return rawSkills.stream()
                .filter(CandidateSpecifications::hasText)
                .map(Skill::normalize)
                .collect(Collectors.toSet());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
