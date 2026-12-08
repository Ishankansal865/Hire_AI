package com.hireai.dto;

import com.hireai.dto.InterviewDtos.QuestionView;
import com.hireai.entity.Evaluation;
import com.hireai.entity.Recommendation;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.HiringDecision;

import java.time.Instant;
import java.util.List;

public final class EvaluationDtos {

    private EvaluationDtos() {}

    public record EvaluationView(Long evaluationId, Long interviewId, double overallScore, double technicalScore,
                                 double communicationScore, double problemSolvingScore, double cultureFitScore,
                                 String summary, List<String> strengths, List<String> weaknesses, Instant createdAt) {
        public static EvaluationView from(Evaluation e) {
            return e == null ? null : new EvaluationView(e.getId(), e.getInterview().getId(), e.getOverallScore(),
                    e.getTechnicalScore(), e.getCommunicationScore(), e.getProblemSolvingScore(),
                    e.getCultureFitScore(), e.getSummary(), e.getStrengths(), e.getWeaknesses(), e.getCreatedAt());
        }
    }

    public record RecommendationView(HiringDecision decision, double confidence, double compositeScore,
                                     String reasoning, List<String> risks, List<String> nextSteps, Instant createdAt) {
        public static RecommendationView from(Recommendation r) {
            return r == null ? null : new RecommendationView(r.getDecision(), r.getConfidence(), r.getCompositeScore(),
                    r.getReasoning(), r.getRisks(), r.getNextSteps(), r.getCreatedAt());
        }
    }

    /** One row of the Interview Evaluation list. */
    public record EvaluationSummary(Long evaluationId, Long interviewId, Long applicationId, String candidateName,
                                    Long jobId, String jobTitle, double overallScore, double technicalScore,
                                    double communicationScore, double problemSolvingScore, double cultureFitScore,
                                    Double matchScore, HiringDecision decision, Double compositeScore,
                                    ApplicationStatus applicationStatus, Instant createdAt) {}

    /** Full interview report: rubric, per-question feedback and the hiring recommendation. */
    public record EvaluationDetail(Long applicationId, Long candidateId, String candidateName, Long jobId, String jobTitle,
                                   ApplicationStatus applicationStatus, Double matchScore, EvaluationView evaluation,
                                   List<QuestionView> questions, RecommendationView recommendation) {}
}
