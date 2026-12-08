package com.hireai.repository;

import com.hireai.entity.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    Optional<Evaluation> findByApplicationId(Long applicationId);

    Optional<Evaluation> findByInterviewId(Long interviewId);

    List<Evaluation> findByApplicationIdIn(Collection<Long> applicationIds);

    @Query("select e from Evaluation e where e.application.job.recruiter.id = :recruiterId order by e.createdAt desc")
    List<Evaluation> findForRecruiter(@Param("recruiterId") Long recruiterId);
}
