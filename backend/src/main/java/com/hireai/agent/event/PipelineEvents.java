package com.hireai.agent.event;

/** Events that move a job or application through the HireAI pipeline. */
public final class PipelineEvents {

    private PipelineEvents() {}

    /** Recruiter created a job → Job Agent enhances and publishes it. */
    public record JobCreated(Long jobId) {}

    /** Candidate applied → Resume Agent analyses the resume. */
    public record ApplicationSubmitted(Long applicationId) {}

    /** Resume analysed → Matching Agent scores and ranks. */
    public record ResumeAnalyzed(Long applicationId) {}

    /** Match score passed the threshold (or recruiter override) → interview scheduled. */
    public record CandidateShortlisted(Long applicationId) {}

    /** Candidate finished the real-time interview → Evaluation Agent writes the report. */
    public record InterviewCompleted(Long interviewId) {}

    /** Report ready → Recommendation Agent makes the hiring call. */
    public record InterviewEvaluated(Long applicationId) {}

    /** Recommendation Agent finished → recruiter is notified. */
    public record RecommendationReady(Long applicationId) {}

    /** Recruiter made the final human decision (HIRED or REJECTED) → candidate is notified. */
    public record DecisionMade(Long applicationId, com.hireai.entity.enums.ApplicationStatus decision) {}

    /** A human interview round was booked, moved, cancelled or is coming up soon. */
    public record ScheduleChanged(Long scheduleId, Change change) {
        public enum Change { SCHEDULED, RESCHEDULED, CANCELLED, REMINDER }
    }
}
