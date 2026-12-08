package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.model.HiringAdvice;
import com.hireai.agent.model.HiringAdvice.LlmAdvice;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.entity.Evaluation;
import com.hireai.entity.Job;
import com.hireai.entity.MatchResult;
import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.HiringDecision;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 🧑‍💼 Recommendation Agent — combines resume, match and interview evidence into a hiring call.
 * Guardrail: the LLM may move at most ONE level away from the score-based decision, so the
 * result is always explainable by the numbers. A human recruiter makes the final hire/reject.
 */
@Component
public class RecommendationAgent extends BaseAgent {

    public static final double W_MATCH = 0.35, W_INTERVIEW = 0.65;

    private static final String SYSTEM = """
            You are the Recommendation Agent of HireAI, acting as a hiring-committee chair.
            Weigh the resume analysis, match score and interview report. Be decisive but fair; cite evidence.
            Ignore protected attributes. The recruiter makes the final decision — you advise.
            Return JSON: decision (STRONG_HIRE | HIRE | HOLD | NO_HIRE), confidence (0-1),
            reasoning (4-6 sentences), risks (array), nextSteps (array, e.g. reference check, team round, offer range).
            """;

    public RecommendationAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.RECOMMENDATION_AGENT;
    }

    public HiringAdvice recommend(Long applicationId, Job job, ResumeProfile resume, MatchResult match, Evaluation eval) {
        double matchScore = match == null ? 0 : match.getOverallScore();
        double interviewScore = eval == null ? 0 : eval.getOverallScore();
        double composite = Math.round((matchScore * W_MATCH + interviewScore * W_INTERVIEW) * 10) / 10.0;
        HiringDecision ruleDecision = HiringDecision.fromScore(composite);

        String prompt = """
                ROLE: %s (%s)
                COMPOSITE SCORE: %.1f → rule-based decision %s
                MATCH: overall %.1f, skills %.1f, experience %.1f. Missing skills: %s. Rationale: %s
                RESUME: %s years. Strengths: %s. Red flags: %s
                INTERVIEW: overall %.1f (technical %.1f, communication %.1f, problem solving %.1f, culture %.1f)
                Summary: %s
                Weaknesses: %s
                """.formatted(job.getTitle(), job.getSeniority(), composite, ruleDecision,
                matchScore, match == null ? 0 : match.getSkillScore(), match == null ? 0 : match.getExperienceScore(),
                match == null ? List.of() : match.getMissingSkills(), match == null ? "" : match.getRationale(),
                resume == null ? "?" : resume.totalExperienceYears(),
                resume == null ? List.of() : resume.strengths(), resume == null ? List.of() : resume.redFlags(),
                interviewScore, eval == null ? 0 : eval.getTechnicalScore(), eval == null ? 0 : eval.getCommunicationScore(),
                eval == null ? 0 : eval.getProblemSolvingScore(), eval == null ? 0 : eval.getCultureFitScore(),
                eval == null ? "" : eval.getSummary(), eval == null ? List.of() : eval.getWeaknesses());

        LlmAdvice r = callJson("APPLICATION", applicationId, SYSTEM, prompt, LlmAdvice.class,
                () -> fallback(ruleDecision, composite, match, eval));

        HiringDecision finalDecision = guardrail(ruleDecision, r.decision());
        double confidence = r.confidence() == null ? 0.6 : Math.max(0, Math.min(1, r.confidence()));
        return new HiringAdvice(finalDecision, confidence, composite, r.reasoning(),
                r.risks() == null ? List.of() : r.risks(), r.nextSteps() == null ? List.of() : r.nextSteps());
    }

    private static HiringDecision guardrail(HiringDecision rule, HiringDecision llm) {
        if (llm == null) return rule;
        int diff = llm.ordinal() - rule.ordinal();
        if (Math.abs(diff) <= 1) return llm;
        return HiringDecision.values()[rule.ordinal() + Integer.signum(diff)];
    }

    private static LlmAdvice fallback(HiringDecision d, double composite, MatchResult match, Evaluation eval) {
        List<String> risks = new ArrayList<>();
        if (match != null && !match.getMissingSkills().isEmpty()) risks.add("Missing skills: " + String.join(", ", match.getMissingSkills()));
        if (eval != null) risks.addAll(eval.getWeaknesses());
        List<String> next = switch (d) {
            case STRONG_HIRE -> List.of("Fast-track to final round with hiring manager", "Prepare competitive offer");
            case HIRE -> List.of("Schedule team/culture round", "Run reference checks");
            case HOLD -> List.of("Conduct a focused technical deep-dive on weak areas", "Compare against other finalists");
            case NO_HIRE -> List.of("Send respectful rejection with feedback", "Keep in talent pool for future roles");
        };
        double distance = Math.min(Math.abs(composite - 55), Math.min(Math.abs(composite - 70), Math.abs(composite - 85)));
        double confidence = Math.round(Math.min(0.95, 0.55 + distance / 30) * 100) / 100.0;
        return new LlmAdvice(d, confidence,
                "Composite score %.1f (match %.1f × 35%%, interview %.1f × 65%%) maps to %s under HireAI's scoring policy."
                        .formatted(composite, match == null ? 0 : match.getOverallScore(),
                                eval == null ? 0 : eval.getOverallScore(), d),
                risks, next);
    }
}
