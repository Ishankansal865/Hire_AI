package com.hireai.agent.model;

import com.hireai.entity.enums.HiringDecision;

import java.util.List;

/** Recommendation Agent output after the guardrail has been applied. */
public record HiringAdvice(HiringDecision decision, double confidence, double compositeScore,
                           String reasoning, List<String> risks, List<String> nextSteps) {

    /** Shape the LLM is asked to return. */
    public record LlmAdvice(HiringDecision decision, Double confidence, String reasoning,
                            List<String> risks, List<String> nextSteps) {}
}
