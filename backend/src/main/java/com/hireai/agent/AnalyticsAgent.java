package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.dto.AnalyticsDtos.Dashboard;
import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.HiringDecision;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 📊 Analytics Agent — reads the recruiter's pipeline metrics and writes actionable insights
 * (bottlenecks, skill shortages, job posts attracting weak matches, next best actions).
 */
@Component
public class AnalyticsAgent extends BaseAgent {

    public record Insights(List<String> insights) {}

    private static final String SYSTEM = """
            You are the Analytics Agent of HireAI, a talent-acquisition analyst.
            From the pipeline metrics JSON, write 3-6 short, specific, actionable insights for the recruiter:
            bottlenecks in the funnel, jobs with weak candidate supply, recurring skill gaps, top candidates to act on.
            Quote numbers. Each insight max 30 words.
            Return JSON: { "insights": [string, ...] }
            """;

    public AnalyticsAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.ANALYTICS_AGENT;
    }

    public List<String> insights(Long recruiterId, Dashboard metrics) {
        String json;
        try {
            json = mapper.writeValueAsString(metrics);
        } catch (Exception e) {
            json = metrics.toString();
        }
        Insights i = callJson("RECRUITER", recruiterId, SYSTEM, "METRICS:\n" + json, Insights.class,
                () -> new Insights(fallback(metrics)));
        return i.insights() == null ? List.of() : i.insights();
    }

    private List<String> fallback(Dashboard d) {
        List<String> out = new ArrayList<>();
        var t = d.totals();
        if (t.applications() == 0) {
            out.add("No applications yet — share your %d published job(s) on more channels.".formatted(t.publishedJobs()));
            return out;
        }
        if (d.shortlistRate() != null) {
            out.add("%.0f%% of %d applicants were shortlisted.".formatted(d.shortlistRate() * 100, t.applications())
                    + (d.shortlistRate() < 0.15 ? " Consider relaxing requirements or the shortlist threshold." : ""));
        }
        if (!d.topSkillGaps().isEmpty()) {
            var g = d.topSkillGaps().get(0);
            out.add("Most common skill gap: \"%s\" (missing in %d candidates) — consider marking it nice-to-have or offering training."
                    .formatted(g.skill(), g.candidatesMissing()));
        }
        if (d.interviewCompletionRate() != null && d.interviewCompletionRate() < 0.6 && t.shortlisted() > 0) {
            out.add("Only %.0f%% of shortlisted candidates completed the AI interview — send reminders."
                    .formatted(d.interviewCompletionRate() * 100));
        }
        long pending = d.decisions().getOrDefault(HiringDecision.STRONG_HIRE, 0L)
                + d.decisions().getOrDefault(HiringDecision.HIRE, 0L) - t.hired();
        if (pending > 0) out.add("%d recommended candidate(s) are awaiting your final decision.".formatted(pending));
        d.jobs().stream().filter(j -> j.applications() >= 3 && j.avgMatchScore() != null && j.avgMatchScore() < 50)
                .forEach(j -> out.add("\"%s\" attracts weak matches (avg %.0f). Review the job description and required skills."
                        .formatted(j.title(), j.avgMatchScore())));
        return out;
    }
}
