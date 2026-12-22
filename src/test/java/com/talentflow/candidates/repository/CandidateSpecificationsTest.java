package com.talentflow.candidates.repository;

import com.talentflow.candidates.domain.Candidate;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.domain.SkillMatchMode;
import com.talentflow.candidates.dto.CandidateSearchCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CandidateSpecificationsTest {

    @Test
    void escapeLikeEscapesWildcardsAndBackslash() {
        assertThat(CandidateSpecifications.escapeLike("50%_done\\test"))
                .isEqualTo("50\\%\\_done\\\\test");
        assertThat(CandidateSpecifications.escapeLike(null)).isEmpty();
        assertThat(CandidateSpecifications.escapeLike("java developer")).isEqualTo("java developer");
    }

    @Test
    @SuppressWarnings("unchecked")
    void allSkillsModeCreatesOneExistsSubqueryPerNormalizedSkill() {
        Root<Candidate> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Subquery<Integer> subquery = mock(Subquery.class);
        Root<Candidate> subRoot = mock(Root.class);
        Join<Object, Object> skillJoin = mock(Join.class);
        Path<Object> path = mock(Path.class);
        Predicate predicate = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(subRoot.get(anyString())).thenReturn(path);
        when(skillJoin.get(anyString())).thenReturn(path);
        when(query.subquery(Integer.class)).thenReturn(subquery);
        when(subquery.from(Candidate.class)).thenReturn(subRoot);
        when(subRoot.join("skills")).thenReturn(skillJoin);
        when(subquery.select(any())).thenReturn(subquery);
        when(subquery.where(any(Predicate[].class))).thenReturn(subquery);
        when(cb.isFalse(any())).thenReturn(predicate);
        when(cb.equal(any(), any())).thenReturn(predicate);
        when(cb.literal(1)).thenReturn(mock(Expression.class));
        when(cb.exists(subquery)).thenReturn(predicate);
        when(cb.and(any(Predicate[].class))).thenReturn(predicate);

        CandidateSearchCriteria criteria = new CandidateSearchCriteria(
                null,
                Set.of(CandidateStatus.INTERVIEW),
                null,
                null,
                Set.of("Java", "  java ", "Spring Boot"),
                SkillMatchMode.ALL,
                null,
                null,
                null,
                null,
                null
        );

        when(path.in(any(Set.class))).thenReturn(predicate);

        Specification<Candidate> spec = CandidateSpecifications.fromCriteria(criteria);
        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isNotNull();
        // "Java" and "  java " deduplicate to 1, plus "Spring Boot" = 2 EXISTS subqueries
        verify(cb, times(2)).exists(subquery);
    }

    @Test
    @SuppressWarnings("unchecked")
    void anySkillsModeCreatesSingleExistsSubquery() {
        Root<Candidate> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Subquery<Integer> subquery = mock(Subquery.class);
        Root<Candidate> subRoot = mock(Root.class);
        Join<Object, Object> skillJoin = mock(Join.class);
        Path<Object> path = mock(Path.class);
        Predicate predicate = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(subRoot.get(anyString())).thenReturn(path);
        when(skillJoin.get(anyString())).thenReturn(path);
        when(query.subquery(Integer.class)).thenReturn(subquery);
        when(subquery.from(Candidate.class)).thenReturn(subRoot);
        when(subRoot.join("skills")).thenReturn(skillJoin);
        when(subquery.select(any())).thenReturn(subquery);
        when(subquery.where(any(Predicate[].class))).thenReturn(subquery);
        when(cb.isFalse(any())).thenReturn(predicate);
        when(cb.equal(any(), any())).thenReturn(predicate);
        when(cb.literal(1)).thenReturn(mock(Expression.class));
        when(cb.exists(subquery)).thenReturn(predicate);
        when(cb.and(any(Predicate[].class))).thenReturn(predicate);
        when(path.in(any(Set.class))).thenReturn(predicate);

        CandidateSearchCriteria criteria = new CandidateSearchCriteria(
                "50%_match",
                null,
                null,
                null,
                Set.of("Java", "Kotlin"),
                SkillMatchMode.ANY,
                null,
                null,
                null,
                null,
                null
        );

        Expression<String> lowerExpr = mock(Expression.class);
        when(cb.lower(any())).thenReturn(lowerExpr);
        when(cb.like(any(), anyString(), eq('\\'))).thenReturn(predicate);
        when(cb.or(any(Predicate[].class))).thenReturn(predicate);

        Specification<Candidate> spec = CandidateSpecifications.fromCriteria(criteria);
        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isNotNull();
        verify(cb, times(1)).exists(subquery);
        verify(cb, times(4)).like(any(), eq("%50\\%\\_match%"), eq('\\'));
    }
}
