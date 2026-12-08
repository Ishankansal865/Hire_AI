package com.hireai.repository;

import com.hireai.entity.Recommendation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {
    Optional<Recommendation> findByApplicationId(Long applicationId);
    List<Recommendation> findByApplicationIdIn(Collection<Long> applicationIds);
}
