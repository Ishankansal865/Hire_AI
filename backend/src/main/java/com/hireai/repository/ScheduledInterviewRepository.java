package com.hireai.repository;

import com.hireai.entity.ScheduledInterview;
import com.hireai.entity.enums.ScheduleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ScheduledInterviewRepository extends JpaRepository<ScheduledInterview, Long> {

    List<ScheduledInterview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId);

    @Query("select s from ScheduledInterview s where s.application.job.recruiter.id = :recruiterId order by s.scheduledAt asc")
    List<ScheduledInterview> findForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("select s from ScheduledInterview s where s.application.candidate.user.id = :userId order by s.scheduledAt asc")
    List<ScheduledInterview> findForCandidateUser(@Param("userId") Long userId);

    @Query("select s from ScheduledInterview s where s.status = :status and s.reminderSent = false "
            + "and s.scheduledAt > :from and s.scheduledAt <= :to")
    List<ScheduledInterview> findDueForReminder(@Param("status") ScheduleStatus status,
                                                @Param("from") Instant from, @Param("to") Instant to);

    /** Rounds of this recruiter that overlap [start, end). */
    @Query("select s from ScheduledInterview s where s.application.job.recruiter.id = :recruiterId "
            + "and s.status = com.hireai.entity.enums.ScheduleStatus.SCHEDULED and s.id <> :excludeId "
            + "and s.scheduledAt < :end")
    List<ScheduledInterview> findScheduledStartingBefore(@Param("recruiterId") Long recruiterId,
                                                         @Param("end") Instant end, @Param("excludeId") Long excludeId);
}
