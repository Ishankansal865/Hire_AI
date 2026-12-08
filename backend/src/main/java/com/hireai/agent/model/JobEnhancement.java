package com.hireai.agent.model;

import java.util.List;

/** Job Agent output. */
public record JobEnhancement(
        String title,
        String seniority,
        String summary,
        String description,
        List<String> responsibilities,
        List<String> requiredSkills,
        List<String> niceToHaveSkills,
        List<String> screeningQuestions,
        List<String> biasFlags) {}
