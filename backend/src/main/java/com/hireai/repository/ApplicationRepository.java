package com.hireai.repository;

import com.hireai.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    long countByCandidateUserId(Long userId);


    boolean existsByJobIdAndCandidateId(Long jobId, Long candidateId);

    List<Application> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    /** Match Ranking: best match first, unscored last. */
    @Query("select a from Application a where a.job.id = :jobId order by a.matchScore desc nulls last, a.createdAt asc")
    List<Application> findRankedByJob(@Param("jobId") Long jobId);

    @Query("select a from Application a where a.job.recruiter.id = :recruiterId order by a.createdAt desc")
    List<Application> findAllForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("select a from Application a where a.candidate.id = :candidateId and a.job.recruiter.id = :recruiterId order by a.createdAt desc")
    List<Application> findByCandidateForRecruiter(@Param("candidateId") Long candidateId, @Param("recruiterId") Long recruiterId);

    /** Applications whose resume has been analysed. */
    @Query("""
            select a from Application a join fetch a.resume r
            where a.job.recruiter.id = :recruiterId and r.analyzedAt is not null
            order by r.analyzedAt desc
            """)
    List<Application> findAnalyzedForRecruiter(@Param("recruiterId") Long recruiterId);

    /** Applications to one job whose resume has been analysed. */
    @Query("""
            select a from Application a join fetch a.resume r
            where a.job.recruiter.id = :recruiterId and a.job.id = :jobId and r.analyzedAt is not null
            order by r.analyzedAt desc
            """)
    List<Application> findAnalyzedForRecruiterAndJob(@Param("recruiterId") Long recruiterId, @Param("jobId") Long jobId);

    List<Application> findByResumeId(Long resumeId);
}
