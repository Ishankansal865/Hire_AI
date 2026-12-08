package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.core.SkillDictionary;
import com.hireai.agent.model.MatchAssessment;
import com.hireai.agent.model.MatchAssessment.SemanticJudgement;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.entity.Job;
import com.hireai.entity.enums.AgentName;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 🎯 Matching Agent — hybrid scoring.
 * Deterministic, explainable parts (skill coverage, experience fit) are combined with an LLM
 * "semantic fit" judgement of transferable experience. Weights: skills 55%, experience 25%, semantic 20%.
 */
@Component
public class MatchingAgent extends BaseAgent {

    public static final double W_SKILL = 0.55, W_EXP = 0.25, W_SEMANTIC = 0.20;

    private static final String SYSTEM = """
            You are the Matching Agent of HireAI. Judge how well the candidate fits the job beyond keyword overlap:
            transferable experience, domain relevance, seniority alignment and trajectory.
            Be fair and evidence-based; ignore name, gender, age, nationality and any protected attributes.
            Return JSON: { "semanticScore": number 0-100, "rationale": "3-4 sentences citing evidence" }
            """;

    public MatchingAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.MATCHING_AGENT;
    }

    public MatchAssessment assess(String subjectType, Long subjectId, Job job, ResumeProfile resume) {
        List<String> required = job.getRequiredSkills();
        List<String> candidateSkills = resume.skills() == null ? List.of() : resume.skills();

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String skill : required) {
            (SkillDictionary.covers(candidateSkills, skill) ? matched : missing).add(skill);
        }
        double skillScore = required.isEmpty() ? 70 : 100.0 * matched.size() / required.size();
        long niceHits = job.getNiceToHaveSkills().stream().filter(s -> SkillDictionary.covers(candidateSkills, s)).count();
        skillScore = Math.min(100, skillScore + Math.min(10, niceHits * 3));

        double experienceScore = experienceScore(job, resume.totalExperienceYears());
        double base = (skillScore * W_SKILL + experienceScore * W_EXP) / (W_SKILL + W_EXP);

        String prompt = """
                JOB: %s (%s)
                Required skills: %s
                Experience required: %s-%s years
                Description: %s

                CANDIDATE: %s, %.1f years experience
                Skills: %s
                Experience: %s
                Summary: %s

                Deterministic pre-scores: skill coverage %.0f/100, experience fit %.0f/100.
                Matched: %s. Missing: %s.
                """.formatted(job.getTitle(), job.getSeniority(), required, job.getExperienceMin(), job.getExperienceMax(),
                truncate(job.getDescription(), 3000), resume.currentTitle(),
                resume.totalExperienceYears() == null ? 0.0 : resume.totalExperienceYears(),
                candidateSkills, resume.experience(), resume.summary(), skillScore, experienceScore, matched, missing);

        SemanticJudgement j = callJson(subjectType, subjectId, SYSTEM, prompt, SemanticJudgement.class,
                () -> new SemanticJudgement(base, fallbackRationale(matched, missing, resume.totalExperienceYears())));

        double semantic = clamp(j.semanticScore() == null ? base : j.semanticScore());
        double overall = round(skillScore * W_SKILL + experienceScore * W_EXP + semantic * W_SEMANTIC);
        return new MatchAssessment(overall, round(skillScore), round(experienceScore), round(semantic),
                matched, missing, j.rationale());
    }

    private static double experienceScore(Job job, Double yearsObj) {
        double years = yearsObj == null ? 0 : yearsObj;
        Integer min = job.getExperienceMin(), max = job.getExperienceMax();
        if (min == null || min == 0) return years > 0 || min != null ? 100 : 80;
        if (years >= min) {
            if (max != null && years > max + 3) return 85; // likely over-qualified
            return 100;
        }
        return clamp(100.0 * years / min);
    }

    private static String fallbackRationale(List<String> matched, List<String> missing, Double years) {
        return "Candidate covers %d of %d required skills%s. %s Estimated experience: %s years."
                .formatted(matched.size(), matched.size() + missing.size(),
                        matched.isEmpty() ? "" : " (" + String.join(", ", matched) + ")",
                        missing.isEmpty() ? "No critical skill gaps detected." : "Gaps: " + String.join(", ", missing) + ".",
                        years == null ? "unknown" : String.format("%.1f", years));
    }

    private static double clamp(double v) { return Math.max(0, Math.min(100, v)); }
    private static double round(double v) { return Math.round(v * 10) / 10.0; }
    private static String truncate(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n) : s; }
}
