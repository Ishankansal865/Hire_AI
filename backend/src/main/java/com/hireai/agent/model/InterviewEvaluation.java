package com.hireai.agent.model;

import java.util.List;

/** Evaluation Agent output. Scores are 0-100 except per-question scores (0-10). */
public record InterviewEvaluation(
        Double overallScore,
        Double technicalScore,
        Double communicationScore,
        Double problemSolvingScore,
        Double cultureFitScore,
        String summary,
        List<String> strengths,
        List<String> weaknesses,
        List<QuestionFeedback> questionFeedback) {

    public record QuestionFeedback(Integer sequence, Double score, String feedback) {}
}
