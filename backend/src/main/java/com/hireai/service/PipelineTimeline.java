package com.hireai.service;

import com.hireai.dto.ApplicationDtos.StepState;
import com.hireai.dto.ApplicationDtos.TimelineStep;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.InterviewStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the per-application view of the HireAI flow:
 * Applied → Resume Agent → Matching Agent → Shortlisted → Interview Agent → Evaluation Agent
 * → Recommendation Agent → Final decision.
 */
@Component
public class PipelineTimeline {

    public List<TimelineStep> build(Application app, MatchResult match, Interview interview,
                                    Evaluation evaluation, Recommendation recommendation) {
        Resume resume = app.getResume();
        ApplicationStatus status = app.getStatus();
        boolean interviewDone = interview != null && interview.getStatus() == InterviewStatus.COMPLETED;
        boolean decided = status == ApplicationStatus.HIRED || status == ApplicationStatus.REJECTED;

        record Raw(String key, String label, String agent, boolean done, Instant at) {}
        List<Raw> raw = List.of(
                new Raw("applied", "Applied", null, true, app.getCreatedAt()),
                new Raw("resume", "Resume analysis", "Resume Agent", resume != null && resume.isAnalyzed(),
                        resume == null ? null : resume.getAnalyzedAt()),
                new Raw("matching", "Match ranking", "Matching Agent", match != null, match == null ? null : match.getCreatedAt()),
                new Raw("shortlist", "Shortlisted", null, interview != null, interview == null ? null : interview.getCreatedAt()),
                new Raw("interview", "AI interview", "Interview Agent", interviewDone, interviewDone ? interview.getEndedAt() : null),
                new Raw("evaluation", "Interview report", "Evaluation Agent", evaluation != null,
                        evaluation == null ? null : evaluation.getCreatedAt()),
                new Raw("recommendation", "Hiring recommendation", "Recommendation Agent", recommendation != null,
                        recommendation == null ? null : recommendation.getCreatedAt()),
                new Raw("decision", status == ApplicationStatus.HIRED ? "Hired" : status == ApplicationStatus.REJECTED ? "Rejected" : "Final decision",
                        null, decided, decided ? app.getUpdatedAt() : null));

        List<TimelineStep> steps = new ArrayList<>();
        boolean currentAssigned = false;
        for (Raw r : raw) {
            StepState state;
            if (r.done()) {
                state = StepState.DONE;
            } else if (status == ApplicationStatus.REJECTED) {
                state = StepState.SKIPPED;
            } else if (!currentAssigned) {
                state = app.getPipelineError() != null ? StepState.FAILED : StepState.CURRENT;
                currentAssigned = true;
            } else {
                state = StepState.PENDING;
            }
            steps.add(new TimelineStep(r.key(), r.label(), r.agent(), state, r.at()));
        }
        return steps;
    }
}
