package com.hireai.agent.model;

import java.util.List;

/** Matching Agent output: deterministic scores plus the LLM's semantic judgement. */
public record MatchAssessment(
        double overallScore,
        double skillScore,
        double experienceScore,
        double semanticScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        String rationale) {

    /** Shape the LLM is asked to return. */
    public record SemanticJudgement(Double semanticScore, String rationale) {}
}
