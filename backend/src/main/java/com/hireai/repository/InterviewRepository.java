package com.hireai.repository;

import com.hireai.entity.Interview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    Optional<Interview> findByApplicationId(Long applicationId);

    List<Interview> findByApplicationIdIn(Collection<Long> applicationIds);

    @Query("select i from Interview i where i.application.candidate.user.id = :userId order by i.createdAt desc")
    List<Interview> findForCandidateUser(@Param("userId") Long userId);

    @Query("select i from Interview i where i.application.job.recruiter.id = :recruiterId order by i.createdAt desc")
    List<Interview> findForRecruiter(@Param("recruiterId") Long recruiterId);
}
