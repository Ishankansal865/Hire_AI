package com.hireai.service.notify;

import com.hireai.agent.event.PipelineEvents.*;
import com.hireai.config.HireAiProperties;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.MeetingMode;
import com.hireai.repository.*;
import com.hireai.service.notify.EmailService.Email;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * 🔔 Turns pipeline and scheduling events into in-app notifications and e-mails for candidates and
 * recruiters. Runs after each transaction commits, on the agent thread pool, so a slow mail server
 * never delays a request or an agent.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PipelineNotifier {

    private final ApplicationRepository applications;
    private final InterviewRepository interviews;
    private final MatchResultRepository matches;
    private final RecommendationRepository recommendations;
    private final ScheduledInterviewRepository schedules;
    private final NotificationService notifications;
    private final HireAiProperties properties;

    // ---------------- pipeline ----------------

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onApplicationSubmitted(ApplicationSubmitted e) {
        safely("application submitted", () -> applications.findById(e.applicationId()).ifPresent(a -> {
            User candidate = a.getCandidate().getUser(), recruiter = a.getJob().getRecruiter();
            String job = a.getJob().getTitle();
            notifications.notify(candidate, "APPLICATION_RECEIVED", "Application received: " + job,
                    "Thanks for applying to " + job + at(a) + ". Our AI agents are reviewing your résumé now; we will let you know what happens next.",
                    "/my/applications",
                    Email.of("We received your application for " + job,
                            "Thanks for applying to " + job + at(a) + ".\n\nOur AI agents are reviewing your résumé now. "
                                    + "We will e-mail you as soon as there is an update, and you can follow every step in HireAI.",
                            "Track your application", "/my/applications"));
            notifications.notify(recruiter, "NEW_APPLICATION", "New application: " + candidate.getFullName(),
                    candidate.getFullName() + " applied to " + job + ". The Résumé and Matching agents are scoring the application.",
                    "/applications/" + a.getId(), null);
        }));
    }

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onShortlisted(CandidateShortlisted e) {
        safely("shortlisted", () -> applications.findById(e.applicationId()).ifPresent(a -> {
            User candidate = a.getCandidate().getUser(), recruiter = a.getJob().getRecruiter();
            String job = a.getJob().getTitle();
            String score = matches.findByApplicationId(a.getId()).map(m -> " (match score " + Math.round(m.getOverallScore()) + ")").orElse("");
            notifications.notify(candidate, "SHORTLISTED", "You're shortlisted for " + job,
                    "Good news! Your profile matched " + job + at(a) + ". Next step: a short AI interview of 6 questions. Start it any time from My applications.",
                    "/my/applications",
                    Email.of("You're shortlisted for " + job,
                            "Good news! Your profile is a strong match for " + job + at(a) + ".\n\n"
                                    + "The next step is a short AI interview: 6 questions, about 15 minutes, in your browser. "
                                    + "You can start it whenever you are ready and pause in between.",
                            "Start your AI interview", "/my/applications"));
            notifications.notify(recruiter, "CANDIDATE_SHORTLISTED", candidate.getFullName() + " shortlisted" + score,
                    candidate.getFullName() + " was shortlisted for " + job + " and invited to the AI interview.",
                    "/applications/" + a.getId(), null);
        }));
    }

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onInterviewCompleted(InterviewCompleted e) {
        safely("interview completed", () -> interviews.findById(e.interviewId()).ifPresent(i -> {
            Application a = i.getApplication();
            User candidate = a.getCandidate().getUser(), recruiter = a.getJob().getRecruiter();
            notifications.notify(candidate, "INTERVIEW_COMPLETED", "Thanks for completing your interview",
                    "Your AI interview for " + a.getJob().getTitle() + " is complete. The hiring team will review the results and get back to you.",
                    "/my/applications", null);
            notifications.notify(recruiter, "INTERVIEW_FINISHED", candidate.getFullName() + " finished the AI interview",
                    "The Evaluation Agent is writing the interview report for " + candidate.getFullName() + " (" + a.getJob().getTitle() + ").",
                    "/applications/" + a.getId(), null);
        }));
    }

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onRecommendationReady(RecommendationReady e) {
        safely("recommendation ready", () -> applications.findById(e.applicationId()).ifPresent(a ->
                recommendations.findByApplicationId(a.getId()).ifPresent(r -> {
                    User candidate = a.getCandidate().getUser(), recruiter = a.getJob().getRecruiter();
                    String decision = r.getDecision().name().replace('_', ' ').toLowerCase(Locale.ROOT);
                    String title = "AI recommendation for " + candidate.getFullName() + ": " + decision;
                    notifications.notify(recruiter, "RECOMMENDATION_READY", title,
                            "Composite score " + Math.round(r.getCompositeScore()) + " for " + a.getJob().getTitle()
                                    + ". Review the report and make the final decision, or schedule the next interview round.",
                            "/applications/" + a.getId(),
                            Email.of(title,
                                    candidate.getFullName() + " has finished the AI interview for " + a.getJob().getTitle() + ".\n\n"
                                            + "AI recommendation: " + decision + " (composite score " + Math.round(r.getCompositeScore()) + ").\n"
                                            + r.getReasoning() + "\n\nThe final decision is yours. You can also schedule the next interview round from the application page.",
                                    "Open the application", "/applications/" + a.getId()));
                })));
    }

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onDecision(DecisionMade e) {
        safely("decision", () -> applications.findById(e.applicationId()).ifPresent(a -> {
            User candidate = a.getCandidate().getUser();
            String job = a.getJob().getTitle();
            if (e.decision() == ApplicationStatus.HIRED) {
                notifications.notify(candidate, "OFFER", "Congratulations! You got an offer for " + job,
                        "The hiring team" + at(a) + " has decided to make you an offer for " + job + ". They will contact you with the details.",
                        "/my/applications",
                        Email.of("Congratulations! Offer for " + job,
                                "We are delighted to tell you that the hiring team" + at(a) + " has decided to make you an offer for " + job + ".\n\n"
                                        + "They will contact you shortly with the details and next steps.",
                                "View your application", "/my/applications"));
            } else if (e.decision() == ApplicationStatus.REJECTED) {
                notifications.notify(candidate, "NOT_SELECTED", "Update on your application for " + job,
                        "Thank you for your interest in " + job + ". After careful review the team decided not to move forward this time.",
                        "/my/applications",
                        Email.of("Update on your application for " + job,
                                "Thank you for your interest in " + job + at(a) + " and for the time you gave us.\n\n"
                                        + "After careful review, the team has decided not to move forward with your application this time. "
                                        + "We encourage you to apply for other roles that match your skills.",
                                "Browse open jobs", "/jobs"));
            }
        }));
    }

    // ---------------- scheduling ----------------

    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onScheduleChanged(ScheduleChanged e) {
        safely("schedule " + e.change(), () -> schedules.findById(e.scheduleId()).ifPresent(s -> {
            Application a = s.getApplication();
            User candidate = a.getCandidate().getUser(), recruiter = a.getJob().getRecruiter();
            String round = s.getRound().label(), job = a.getJob().getTitle(), when = when(s);
            String phrase = s.getRound() == com.hireai.entity.enums.InterviewRound.HR ? "HR round" : round.toLowerCase(Locale.ROOT);
            String details = details(s);
            String invite = CalendarInvite.of(s);
            switch (e.change()) {
                case SCHEDULED -> {
                    notifications.notify(candidate, "INTERVIEW_SCHEDULED", round + " scheduled: " + job,
                            round + " for " + job + " on " + when + ".", "/schedule",
                            new Email(round + " scheduled: " + job + " – " + when,
                                    "Your " + phrase + " for " + job + at(a) + " has been scheduled.\n\n" + details
                                            + "\n\nThe calendar invite is attached. Please be ready a few minutes early.",
                                    "View your schedule", "/schedule", invite));
                    notifications.notify(recruiter, "INTERVIEW_BOOKED", round + " booked with " + candidate.getFullName(),
                            when + " · " + s.getMode().label() + ". The candidate has been notified.", "/schedule",
                            new Email(round + " booked with " + candidate.getFullName() + " – " + when,
                                    "You scheduled a " + phrase + " with " + candidate.getFullName() + " for " + job + ".\n\n" + details,
                                    "Open the schedule", "/schedule", invite));
                }
                case RESCHEDULED -> {
                    notifications.notify(candidate, "INTERVIEW_RESCHEDULED", round + " moved to " + when,
                            "Your " + phrase + " for " + job + " has a new time: " + when + ".", "/schedule",
                            new Email(round + " rescheduled: " + job + " – " + when,
                                    "Your " + phrase + " for " + job + at(a) + " has been moved.\n\nNew details:\n" + details
                                            + "\n\nThe updated calendar invite is attached and replaces the old one.",
                                    "View your schedule", "/schedule", invite));
                    notifications.notify(recruiter, "INTERVIEW_RESCHEDULED", round + " with " + candidate.getFullName() + " moved",
                            "New time: " + when + ". The candidate has been notified.", "/schedule", null);
                }
                case CANCELLED -> {
                    String reason = s.getCancelReason() == null ? "" : "\n\nReason: " + s.getCancelReason();
                    notifications.notify(candidate, "INTERVIEW_CANCELLED", round + " cancelled: " + job,
                            "Your " + phrase + " on " + when + " has been cancelled." + reason.replace("\n\n", " "), "/schedule",
                            new Email(round + " cancelled: " + job,
                                    "Your " + phrase + " for " + job + at(a) + " on " + when + " has been cancelled." + reason
                                            + "\n\nThe recruiter will contact you if a new time is arranged.",
                                    "View your schedule", "/schedule", invite));
                    notifications.notify(recruiter, "INTERVIEW_CANCELLED", round + " with " + candidate.getFullName() + " cancelled",
                            "The candidate has been notified.", "/schedule", null);
                }
                case REMINDER -> {
                    String subject = "Reminder: " + round + " on " + when;
                    notifications.notify(candidate, "INTERVIEW_REMINDER", subject, job + at(a) + ". " + s.getMode().label()
                                    + (s.getLocation() == null ? "" : " · " + s.getLocation()), "/schedule",
                            new Email(subject, "This is a reminder about your " + phrase + " for " + job + at(a) + ".\n\n" + details
                                    + "\n\nGood luck!", "View your schedule", "/schedule", invite));
                    notifications.notify(recruiter, "INTERVIEW_REMINDER", "Reminder: " + round + " with " + candidate.getFullName(),
                            when + " · " + job, "/schedule",
                            new Email(subject, "Reminder: " + phrase + " with " + candidate.getFullName()
                                    + " for " + job + ".\n\n" + details, "Open the schedule", "/schedule", invite));
                }
            }
        }));
    }

    // ---------------- helpers ----------------

    private String when(ScheduledInterview s) {
        ZoneId zone = zone();
        return DateTimeFormatter.ofPattern("EEE, d MMM yyyy 'at' h:mm a z", Locale.ENGLISH).format(s.getScheduledAt().atZone(zone));
    }

    private String details(ScheduledInterview s) {
        StringBuilder sb = new StringBuilder()
                .append("When: ").append(when(s)).append(" (").append(s.getDurationMinutes()).append(" minutes)\n")
                .append("Mode: ").append(s.getMode().label());
        if (s.getLocation() != null) sb.append("\n").append(s.getMode() == MeetingMode.ONLINE ? "Meeting link: " : "Address: ").append(s.getLocation());
        if (s.getInterviewerName() != null) sb.append("\nInterviewer: ").append(s.getInterviewerName());
        if (s.getNotes() != null) sb.append("\nNotes: ").append(s.getNotes());
        return sb.toString();
    }

    private ZoneId zone() {
        try {
            return ZoneId.of(properties.mail().timeZone());
        } catch (Exception ex) {
            return ZoneId.systemDefault();
        }
    }

    private static String at(Application a) {
        String company = a.getJob().getRecruiter().getCompany();
        return company == null || company.isBlank() ? "" : " at " + company;
    }

    private static void safely(String what, Runnable r) {
        try {
            r.run();
        } catch (Exception ex) {
            log.warn("Notification for {} failed: {}", what, ex.getMessage());
        }
    }
}
