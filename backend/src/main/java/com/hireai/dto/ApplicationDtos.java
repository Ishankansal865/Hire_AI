package com.hireai.dto;

import com.hireai.dto.EvaluationDtos.EvaluationView;
import com.hireai.dto.EvaluationDtos.RecommendationView;
import com.hireai.dto.MatchingDtos.MatchView;
import com.hireai.dto.ResumeDtos.ResumeView;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.HiringDecision;
import com.hireai.entity.enums.InterviewStatus;

import java.time.Instant;
import java.util.List;

public final class ApplicationDtos {

    private ApplicationDtos() {}

    /** What a candidate sees about their own application. */
    public record CandidateApplicationView(Long applicationId, Long jobId, String jobTitle, String company,
                                           ApplicationStatus status, Long interviewId, InterviewStatus interviewStatus,
                                           List<TimelineStep> timeline, Instant appliedAt) {}

    /** One ranked row in a job's candidate list. */
    public record RankedCandidate(Long applicationId, Long candidateId, Integer rank, String candidateName, String email,
                                  ApplicationStatus status, Double matchScore, Double interviewScore,
                                  HiringDecision decision, Instant appliedAt) {}

    /** One step of the end-to-end pipeline for an application. */
    public record TimelineStep(String key, String label, String agent, StepState state, Instant at) {}

    public enum StepState { DONE, CURRENT, PENDING, SKIPPED, FAILED }

    /** Everything about one application, for the recruiter. */
    public record ApplicationDetail(Long applicationId, Long jobId, String jobTitle, Long candidateId, String candidateName,
                                    String candidateEmail, ApplicationStatus status, Integer rankInJob, int shortlistThreshold,
                                    String coverLetter, Long resumeId, String resumeFileName, Long interviewId,
                                    InterviewStatus interviewStatus, Long evaluationId, ResumeView resume, MatchView match,
                                    EvaluationView evaluation, RecommendationView recommendation,
                                    List<TimelineStep> timeline, String pipelineError, Instant appliedAt) {}
}
