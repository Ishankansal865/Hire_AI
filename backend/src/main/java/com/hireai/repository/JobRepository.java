package com.hireai.repository;

import com.hireai.entity.Job;
import com.hireai.entity.enums.JobStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {

    long countByRecruiterId(Long recruiterId);


    Page<Job> findByStatusOrderByPublishedAtDesc(JobStatus status, Pageable pageable);

    List<Job> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);

    /** Serialises concurrent re-ranking of the same job's applications. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from Job j where j.id = :id")
    Optional<Job> lockById(@Param("id") Long id);
}
