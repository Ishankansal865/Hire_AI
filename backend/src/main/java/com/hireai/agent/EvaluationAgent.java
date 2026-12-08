package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.model.InterviewEvaluation;
import com.hireai.agent.model.InterviewEvaluation.QuestionFeedback;
import com.hireai.agent.model.TranscriptEntry;
import com.hireai.entity.Job;
import com.hireai.entity.enums.AgentName;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 🧪 Evaluation Agent — scores the interview transcript against a structured rubric
 * (technical depth, communication, problem solving, culture/values alignment) with per-question feedback.
 */
@Component
public class EvaluationAgent extends BaseAgent {

    private static final String SYSTEM = """
            You are the Evaluation Agent of HireAI, a rigorous, unbiased interview assessor.
            Score the transcript using this rubric (0-100 each):
            - technicalScore: correctness and depth on the role's required skills
            - communicationScore: clarity, structure, conciseness
            - problemSolvingScore: reasoning, trade-offs, handling ambiguity
            - cultureFitScore: collaboration, ownership, growth mindset (NOT personal similarity)
            overallScore = weighted: technical 40%, problemSolving 25%, communication 20%, cultureFit 15%.
            Base scores ONLY on evidence in the answers. Short or evasive answers score low.
            Return JSON: overallScore, technicalScore, communicationScore, problemSolvingScore, cultureFitScore (numbers),
            summary (4-5 sentences), strengths (array), weaknesses (array),
            questionFeedback (array of { "sequence": int, "score": number 0-10, "feedback": string }).
            """;

    private static final Set<String> STAR = Set.of("situation", "task", "result", "outcome", "learned", "impact", "because", "decided");

    public EvaluationAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.EVALUATION_AGENT;
    }

    public InterviewEvaluation evaluate(Long interviewId, Job job, List<TranscriptEntry> turns) {
        String transcript = turns.stream()
                .map(t -> "Q%d [%s]: %s\nA: %s".formatted(t.sequence(), t.category(), t.question(), t.answer()))
                .collect(Collectors.joining("\n\n"));
        String prompt = "ROLE: %s (%s)\nREQUIRED SKILLS: %s\n\nTRANSCRIPT:\n%s"
                .formatted(job.getTitle(), job.getSeniority(), job.getRequiredSkills(), transcript);

        InterviewEvaluation e = callJson("INTERVIEW", interviewId, SYSTEM, prompt, InterviewEvaluation.class,
                () -> fallback(job, turns));
        return withComputedOverall(e);
    }

    /** Recompute overall from the rubric so the weighting is always consistent. */
    private InterviewEvaluation withComputedOverall(InterviewEvaluation e) {
        double t = v(e.technicalScore()), p = v(e.problemSolvingScore()), c = v(e.communicationScore()), f = v(e.cultureFitScore());
        double overall = Math.round((t * 0.40 + p * 0.25 + c * 0.20 + f * 0.15) * 10) / 10.0;
        return new InterviewEvaluation(overall, t, c, p, f, e.summary(),
                e.strengths() == null ? List.of() : e.strengths(),
                e.weaknesses() == null ? List.of() : e.weaknesses(),
                e.questionFeedback() == null ? List.of() : e.questionFeedback());
    }

    private InterviewEvaluation fallback(Job job, List<TranscriptEntry> turns) {
        List<QuestionFeedback> feedback = new ArrayList<>();
        Map<String, List<Double>> byCategory = new HashMap<>();
        List<Double> communication = new ArrayList<>();

        for (TranscriptEntry t : turns) {
            String a = t.answer() == null ? "" : t.answer().toLowerCase(Locale.ROOT);
            int words = a.isBlank() ? 0 : a.split("\\s+").length;
            double score = Math.min(7, words / 15.0);                        // substance
            long skillHits = job.getRequiredSkills().stream().filter(a::contains).count();
            score += Math.min(2, skillHits);                                  // relevance
            if (STAR.stream().anyMatch(a::contains)) score += 1;              // structure
            score = Math.min(10, Math.round(score * 10) / 10.0);
            feedback.add(new QuestionFeedback(t.sequence(), score, words < 25
                    ? "Answer was brief; more concrete detail and examples were expected."
                    : "Reasonably detailed answer" + (skillHits > 0 ? " referencing relevant skills." : ".")));
            byCategory.computeIfAbsent(t.category() == null ? "GENERAL" : t.category(), k -> new ArrayList<>()).add(score * 10);
            communication.add(Math.min(100, words >= 40 && words <= 250 ? 80 + skillHits * 5 : words * 2.0));
        }
        double technical = avg(byCategory.get("TECHNICAL"), avgAll(byCategory));
        double problem = avg(merge(byCategory.get("SITUATIONAL"), byCategory.get("TECHNICAL")), technical);
        double culture = avg(merge(byCategory.get("BEHAVIORAL"), merge(byCategory.get("INTRO"), byCategory.get("CLOSING"))), avgAll(byCategory));
        double comm = avg(communication, 50);

        List<String> strengths = new ArrayList<>(), weaknesses = new ArrayList<>();
        (technical >= 60 ? strengths : weaknesses).add(technical >= 60 ? "Solid technical explanations" : "Technical answers lacked depth");
        (comm >= 60 ? strengths : weaknesses).add(comm >= 60 ? "Communicates clearly with adequate detail" : "Answers were too short or unstructured");

        return new InterviewEvaluation(null, technical, comm, problem, culture,
                "Heuristic evaluation of %d answers (LLM unavailable). Technical %.0f, communication %.0f, problem solving %.0f, culture %.0f."
                        .formatted(turns.size(), technical, comm, problem, culture),
                strengths, weaknesses, feedback);
    }

    private static double v(Double d) { return d == null ? 0 : Math.max(0, Math.min(100, d)); }

    private static double avg(List<Double> l, double dflt) {
        return l == null || l.isEmpty() ? dflt : Math.round(l.stream().mapToDouble(Double::doubleValue).average().orElse(dflt) * 10) / 10.0;
    }

    private static double avgAll(Map<String, List<Double>> m) {
        return avg(m.values().stream().flatMap(List::stream).toList(), 0);
    }

    private static List<Double> merge(List<Double> a, List<Double> b) {
        List<Double> r = new ArrayList<>();
        if (a != null) r.addAll(a);
        if (b != null) r.addAll(b);
        return r;
    }
}
