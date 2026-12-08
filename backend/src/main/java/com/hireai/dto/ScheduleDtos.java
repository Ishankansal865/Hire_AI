package com.hireai.dto;

import com.hireai.entity.ScheduledInterview;
import com.hireai.entity.User;
import com.hireai.entity.enums.InterviewRound;
import com.hireai.entity.enums.MeetingMode;
import com.hireai.entity.enums.ScheduleStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ScheduleDtos {

    private ScheduleDtos() {}

    /** Book or move an interview round. {@code scheduledAt} is an ISO-8601 instant (UTC). */
    public record ScheduleRequest(
            @NotNull InterviewRound round,
            @NotNull Instant scheduledAt,
            @NotNull @Min(15) @Max(480) Integer durationMinutes,
            @NotNull MeetingMode mode,
            @Size(max = 500) String location,
            @Size(max = 120) String interviewerName,
            @Size(max = 2000) String notes) {}

    public record CancelRequest(@Size(max = 500) String reason) {}

    public record CompleteRequest(@Size(max = 4000) String outcome) {}

    public record ScheduleView(Long id, Long applicationId, Long jobId, String jobTitle, String company,
                               Long candidateId, String candidateName, String candidateEmail,
                               String recruiterName, String recruiterEmail,
                               InterviewRound round, String roundLabel, Instant scheduledAt, Instant endsAt,
                               int durationMinutes, MeetingMode mode, String modeLabel, String location,
                               String interviewerName, String notes, ScheduleStatus status,
                               String cancelReason, String outcome, Instant createdAt) {

        public static ScheduleView from(ScheduledInterview s, boolean forRecruiter) {
            var app = s.getApplication();
            User candidate = app.getCandidate().getUser();
            User recruiter = app.getJob().getRecruiter();
            return new ScheduleView(s.getId(), app.getId(), app.getJob().getId(), app.getJob().getTitle(), recruiter.getCompany(),
                    app.getCandidate().getId(), candidate.getFullName(), candidate.getEmail(),
                    recruiter.getFullName(), recruiter.getEmail(),
                    s.getRound(), s.getRound().label(), s.getScheduledAt(), s.endsAt(), s.getDurationMinutes(),
                    s.getMode(), s.getMode().label(), s.getLocation(), s.getInterviewerName(), s.getNotes(), s.getStatus(),
                    s.getCancelReason(), forRecruiter ? s.getOutcome() : null, s.getCreatedAt());
        }
    }
}
