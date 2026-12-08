package com.hireai.agent;

import com.hireai.agent.event.PipelineEvents.*;
import com.hireai.repository.InterviewRepository;
import com.hireai.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 🧭 Orchestrator Agent — runs the whole HireAI flow. Each step starts only after the previous
 * step's transaction has committed, and runs on the "agentExecutor" thread pool so no HTTP
 * request ever waits for an LLM call.
 *
 * <pre>
 *  👨‍💼 Recruiter → Create Job → 🤖 Job Agent → Job Published
 *  👨‍🎓 Candidate Applies → 📄 Resume Agent → Resume Analysis
 *                       → 🎯 Matching Agent → Match Ranking → Candidate Shortlisted
 *                       → 🎤 Interview Agent → Real-time AI Interview (candidate-driven, WebSocket/REST)
 *  Interview Completed  → 🧪 Evaluation Agent → Interview Report
 *                       → 🧑‍💼 Recommendation Agent → Hiring Recommendation
 *  📊 Analytics Agent → Recruiter Dashboard (on demand)
 * </pre>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrchestratorAgent {

    private final JobService jobService;
    private final ResumeService resumeService;
    private final MatchingService matchingService;
    private final InterviewService interviewService;
    private final EvaluationService evaluationService;
    private final RecommendationService recommendationService;
    private final ApplicationService applicationService;
    private final InterviewRepository interviews;

    /** Create Job → 🤖 Job Agent → Job Published */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onJobCreated(JobCreated e) {
        try {
            jobService.runJobAgent(e.jobId());
        } catch (Exception ex) {
            log.error("Job Agent failed for job {}", e.jobId(), ex);
            jobService.markAgentFailed(e.jobId());
        }
    }

    /** Candidate Applies → 📄 Resume Agent → Resume Analysis */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onApplicationSubmitted(ApplicationSubmitted e) {
        step(e.applicationId(), "Resume Agent", () -> resumeService.analyze(e.applicationId()));
    }

    /** Resume Analysis → 🎯 Matching Agent → Match Ranking → (Candidate Shortlisted) */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onResumeAnalyzed(ResumeAnalyzed e) {
        step(e.applicationId(), "Matching Agent", () -> matchingService.match(e.applicationId()));
    }

    /** Candidate Shortlisted → 🎤 Interview scheduled (the candidate starts it) */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onShortlisted(CandidateShortlisted e) {
        step(e.applicationId(), "Interview scheduling", () -> interviewService.scheduleFor(e.applicationId()));
    }

    /** Real-time AI Interview done → 🧪 Evaluation Agent → Interview Report */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onInterviewCompleted(InterviewCompleted e) {
        Long applicationId = applicationIdFor(e.interviewId());
        step(applicationId, "Evaluation Agent", () -> evaluationService.evaluate(e.interviewId()));
    }

    /** Interview Report → 🧑‍💼 Recommendation Agent → Hiring Recommendation */
    @Async("agentExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onInterviewEvaluated(InterviewEvaluated e) {
        step(e.applicationId(), "Recommendation Agent", () -> recommendationService.recommend(e.applicationId()));
    }

    @Transactional(readOnly = true)
    public Long applicationIdFor(Long interviewId) {
        return interviews.findById(interviewId).map(i -> i.getApplication().getId()).orElse(null);
    }

    private void step(Long applicationId, String name, Runnable action) {
        try {
            action.run();
        } catch (Exception ex) {
            log.error("{} failed for application {}", name, applicationId, ex);
            if (applicationId != null) applicationService.markPipelineError(applicationId, name + " failed: " + ex.getMessage());
        }
    }
}
