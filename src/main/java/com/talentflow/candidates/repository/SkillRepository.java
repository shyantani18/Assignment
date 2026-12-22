package com.talentflow.candidates.repository;

import com.talentflow.candidates.domain.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    Optional<Skill> findByName(String name);

    List<Skill> findByNameIn(Collection<String> names);

    List<Skill> findAllByOrderByDisplayNameAsc();
}
