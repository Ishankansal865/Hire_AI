package com.hireai.repository;

import com.hireai.entity.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    Optional<Candidate> findByUserId(Long userId);

    /** Candidates who applied to at least one of the recruiter's jobs. */
    @Query("select distinct a.candidate from Application a where a.job.recruiter.id = :recruiterId")
    List<Candidate> findApplicantsOfRecruiter(@Param("recruiterId") Long recruiterId);
}
