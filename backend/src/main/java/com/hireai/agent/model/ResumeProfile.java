package com.hireai.agent.model;

import com.hireai.entity.Resume;

import java.util.List;

/** Resume Agent output, also used as the resume input for the other agents. */
public record ResumeProfile(
        String candidateName,
        String email,
        String phone,
        String currentTitle,
        Double totalExperienceYears,
        List<String> skills,
        List<String> education,
        List<String> experience,
        List<String> certifications,
        String summary,
        List<String> strengths,
        List<String> redFlags) {

    public static ResumeProfile of(Resume r) {
        if (r == null || !r.isAnalyzed()) return null;
        return new ResumeProfile(r.getParsedName(), r.getEmail(), r.getPhone(), r.getCurrentTitle(),
                r.getTotalExperienceYears(), r.getSkills(), r.getEducation(), r.getExperience(),
                r.getCertifications(), r.getSummary(), r.getStrengths(), r.getRedFlags());
    }
}
