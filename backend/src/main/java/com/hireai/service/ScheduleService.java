package com.hireai.service;

import com.hireai.agent.event.PipelineEvents.ScheduleChanged;
import com.hireai.agent.event.PipelineEvents.ScheduleChanged.Change;
import com.hireai.dto.ScheduleDtos.*;
import com.hireai.entity.Application;
import com.hireai.entity.ScheduledInterview;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.MeetingMode;
import com.hireai.entity.enums.ScheduleStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.ScheduledInterviewRepository;
import com.hireai.repository.UserRepository;
import com.hireai.service.notify.CalendarInvite;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** 📅 Human interview rounds after the AI interview: book, move, cancel, complete, remind. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleService {

    /** A round can be booked once the candidate is shortlisted and until the final decision. */
    private static final Set<ApplicationStatus> SCHEDULABLE = EnumSet.of(ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEWING, ApplicationStatus.INTERVIEWED, ApplicationStatus.EVALUATED, ApplicationStatus.RECOMMENDED);

    private final ScheduledInterviewRepository schedules;
    private final ApplicationService applicationService;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    // ---------------- Recruiter ----------------

    @Transactional
    public ScheduleView schedule(Long applicationId, Long recruiterId, ScheduleRequest req) {
        Application app = applicationService.findOwned(applicationId, recruiterId);
        if (!SCHEDULABLE.contains(app.getStatus())) {
            throw ApiException.conflict(app.getStatus() == ApplicationStatus.HIRED || app.getStatus() == ApplicationStatus.REJECTED
                    ? "A final decision has already been made for this candidate"
                    : "Shortlist the candidate before scheduling an interview");
        }
        validate(req, recruiterId, 0L);
        ScheduledInterview s = new ScheduledInterview();
        s.setApplication(app);
        s.setScheduledBy(users.getReferenceById(recruiterId));
        apply(s, req);
        schedules.save(s);
        events.publishEvent(new ScheduleChanged(s.getId(), Change.SCHEDULED));
        return ScheduleView.from(s, true);
    }

    @Transactional
    public ScheduleView reschedule(Long id, Long recruiterId, ScheduleRequest req) {
        ScheduledInterview s = findOwned(id, recruiterId);
        requireScheduled(s);
        validate(req, recruiterId, s.getId());
        apply(s, req);
        s.setReminderSent(false);
        s.setSequence(s.getSequence() + 1);
        events.publishEvent(new ScheduleChanged(s.getId(), Change.RESCHEDULED));
        return ScheduleView.from(s, true);
    }

    @Transactional
    public ScheduleView cancel(Long id, Long recruiterId, CancelRequest req) {
        ScheduledInterview s = findOwned(id, recruiterId);
        requireScheduled(s);
        s.setStatus(ScheduleStatus.CANCELLED);
        s.setCancelReason(req == null || req.reason() == null || req.reason().isBlank() ? null : req.reason().trim());
        s.setSequence(s.getSequence() + 1);
        events.publishEvent(new ScheduleChanged(s.getId(), Change.CANCELLED));
        return ScheduleView.from(s, true);
    }

    @Transactional
    public ScheduleView complete(Long id, Long recruiterId, CompleteRequest req) {
        ScheduledInterview s = findOwned(id, recruiterId);
        requireScheduled(s);
        if (s.getScheduledAt().isAfter(Instant.now())) throw ApiException.conflict("This interview has not started yet");
        s.setStatus(ScheduleStatus.COMPLETED);
        s.setOutcome(req == null || req.outcome() == null || req.outcome().isBlank() ? null : req.outcome().trim());
        return ScheduleView.from(s, true);
    }

    @Transactional(readOnly = true)
    public List<ScheduleView> forRecruiter(Long recruiterId) {
        return schedules.findForRecruiter(recruiterId).stream().map(s -> ScheduleView.from(s, true)).toList();
    }

    @Transactional(readOnly = true)
    public List<ScheduleView> forApplication(Long applicationId, Long recruiterId) {
        applicationService.findOwned(applicationId, recruiterId);
        return schedules.findByApplicationIdOrderByScheduledAtAsc(applicationId).stream().map(s -> ScheduleView.from(s, true)).toList();
    }

    // ---------------- Candidate ----------------

    @Transactional(readOnly = true)
    public List<ScheduleView> forCandidate(Long userId) {
        return schedules.findForCandidateUser(userId).stream().map(s -> ScheduleView.from(s, false)).toList();
    }

    // ---------------- Both ----------------

    /** .ics calendar file, for the recruiter who owns the job or the candidate being interviewed. */
    @Transactional(readOnly = true)
    public String calendarFile(Long id, Long userId) {
        ScheduledInterview s = find(id);
        Application app = s.getApplication();
        boolean allowed = app.getJob().getRecruiter().getId().equals(userId) || app.getCandidate().getUser().getId().equals(userId);
        if (!allowed) throw ApiException.forbidden("Not your interview");
        return CalendarInvite.of(s);
    }

    /** Every 5 minutes: remind both sides about rounds starting in the next 24 hours. */
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    @Transactional
    public void sendReminders() {
        Instant now = Instant.now();
        var due = schedules.findDueForReminder(ScheduleStatus.SCHEDULED, now, now.plus(Duration.ofHours(24)));
        for (ScheduledInterview s : due) {
            s.setReminderSent(true);
            events.publishEvent(new ScheduleChanged(s.getId(), Change.REMINDER));
        }
        if (!due.isEmpty()) log.info("Queued reminders for {} interview(s)", due.size());
    }

    // ---------------- helpers ----------------

    private void validate(ScheduleRequest req, Long recruiterId, Long excludeId) {
        Instant now = Instant.now();
        if (req.scheduledAt().isBefore(now.plus(Duration.ofMinutes(5)))) throw ApiException.badRequest("Pick a time in the future");
        if (req.scheduledAt().isAfter(now.plus(Duration.ofDays(366)))) throw ApiException.badRequest("Pick a time within the next year");
        if (req.mode() != MeetingMode.PHONE && (req.location() == null || req.location().isBlank())) {
            throw ApiException.badRequest(req.mode() == MeetingMode.ONLINE ? "Add the meeting link" : "Add the address of the interview");
        }
        Instant start = req.scheduledAt(), end = start.plus(Duration.ofMinutes(req.durationMinutes()));
        schedules.findScheduledStartingBefore(recruiterId, end, excludeId).stream()
                .filter(o -> o.endsAt().isAfter(start))
                .findFirst()
                .ifPresent(o -> {
                    throw ApiException.conflict("You already have an interview at that time: " + o.getRound().label()
                            + " with " + o.getApplication().getCandidate().getUser().getFullName());
                });
    }

    private static void apply(ScheduledInterview s, ScheduleRequest req) {
        s.setRound(req.round());
        s.setScheduledAt(req.scheduledAt());
        s.setDurationMinutes(req.durationMinutes());
        s.setMode(req.mode());
        s.setLocation(blankToNull(req.location()));
        s.setInterviewerName(blankToNull(req.interviewerName()));
        s.setNotes(blankToNull(req.notes()));
    }

    private static void requireScheduled(ScheduledInterview s) {
        if (s.getStatus() != ScheduleStatus.SCHEDULED) throw ApiException.conflict("This interview is already " + s.getStatus().name().toLowerCase());
    }

    private ScheduledInterview find(Long id) {
        return schedules.findById(id).orElseThrow(() -> ApiException.notFound("Scheduled interview", id));
    }

    private ScheduledInterview findOwned(Long id, Long recruiterId) {
        ScheduledInterview s = find(id);
        if (!s.getApplication().getJob().getRecruiter().getId().equals(recruiterId)) throw ApiException.forbidden("Not your job");
        return s;
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
