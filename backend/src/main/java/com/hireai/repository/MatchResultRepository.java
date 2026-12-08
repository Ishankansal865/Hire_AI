package com.hireai.repository;

import com.hireai.entity.MatchResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {
    Optional<MatchResult> findByApplicationId(Long applicationId);
    List<MatchResult> findByApplicationIdIn(Collection<Long> applicationIds);
}
