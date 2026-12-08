package com.hireai.entity;

import com.hireai.entity.enums.InterviewRound;
import com.hireai.entity.enums.MeetingMode;
import com.hireai.entity.enums.ScheduleStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A human interview round (technical, HR, …) the recruiter booked with a candidate. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "scheduled_interviews", indexes = {@Index(columnList = "status, scheduledAt")})
public class ScheduledInterview extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scheduled_by_id", nullable = false)
    private User scheduledBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewRound round;

    @Column(nullable = false)
    private Instant scheduledAt;

    @Column(nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeetingMode mode;

    /** Meeting link for online interviews, address for in-person ones. */
    @Column(length = 500)
    private String location;

    @Column(length = 120)
    private String interviewerName;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScheduleStatus status = ScheduleStatus.SCHEDULED;

    @Column(length = 500)
    private String cancelReason;

    /** Outcome notes the recruiter adds when marking the round completed. */
    @Column(columnDefinition = "TEXT")
    private String outcome;

    private boolean reminderSent;

    /** Bumped on every reschedule so calendar apps replace the old event. */
    private int sequence;

    public Instant endsAt() { return scheduledAt.plusSeconds(durationMinutes * 60L); }
}
