package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.model.NextQuestion;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.agent.model.TranscriptEntry;
import com.hireai.entity.Job;
import com.hireai.entity.enums.AgentName;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 🎤 Interview Agent — runs an adaptive, real-time interview.
 * Each question is generated from the job, the candidate's resume and everything said so far,
 * so it can probe weak answers, dig into claimed skills and cover missing skills.
 */
@Component
public class InterviewAgent extends BaseAgent {

    private static final String SYSTEM = """
            You are the Interview Agent of HireAI, a friendly, professional interviewer running a live text interview.
            Ask exactly ONE question at a time. Adapt: if the last answer was vague, ask a probing follow-up;
            otherwise move to an uncovered area. Cover: intro → technical depth on required skills →
            problem solving / system design → behavioural (STAR) → closing. Keep questions under 60 words.
            Never ask about age, family, religion, nationality, health or other protected attributes.
            Return JSON: { "question": string, "category": one of INTRO, TECHNICAL, BEHAVIORAL, SITUATIONAL, CLOSING }
            """;

    public InterviewAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.INTERVIEW_AGENT;
    }

    public NextQuestion nextQuestion(Long interviewId, Job job, ResumeProfile resume, List<TranscriptEntry> history,
                                     int questionNumber, int totalQuestions, List<String> missingSkills) {
        String transcript = history.stream()
                .map(t -> "Q%d [%s]: %s\nA: %s".formatted(t.sequence(), t.category(), t.question(),
                        t.answer() == null ? "(no answer)" : t.answer()))
                .collect(Collectors.joining("\n\n"));
        String prompt = """
                ROLE: %s (%s). Required skills: %s. Skills the candidate seems to lack: %s
                CANDIDATE: %s, %s years. Skills: %s
                This will be question %d of %d.%s

                TRANSCRIPT SO FAR:
                %s
                """.formatted(job.getTitle(), job.getSeniority(), job.getRequiredSkills(), missingSkills,
                resume == null ? "unknown" : resume.currentTitle(),
                resume == null ? "?" : resume.totalExperienceYears(),
                resume == null ? List.of() : resume.skills(),
                questionNumber, totalQuestions,
                questionNumber == totalQuestions ? " This is the final question — make it a CLOSING question." : "",
                transcript.isBlank() ? "(interview just started)" : transcript);

        return callJson("INTERVIEW", interviewId, SYSTEM, prompt, NextQuestion.class,
                () -> fallback(job, missingSkills, questionNumber, totalQuestions));
    }

    private NextQuestion fallback(Job job, List<String> missing, int n, int total) {
        List<String> skills = job.getRequiredSkills();
        if (n == 1) {
            return new NextQuestion("Welcome! To start, please walk me through your background and what draws you to the "
                    + job.getTitle() + " role.", "INTRO");
        }
        if (n == total) {
            return new NextQuestion("Thanks for your answers. Where do you see yourself growing in this role over the next "
                    + "two years, and do you have any questions for us?", "CLOSING");
        }
        int technicalSlot = n - 2;
        if (technicalSlot < Math.min(2, skills.size())) {
            String skill = skills.get(technicalSlot);
            return new NextQuestion("Tell me about the most complex problem you solved using " + skill
                    + ". What trade-offs did you consider and what was the outcome?", "TECHNICAL");
        }
        if (!missing.isEmpty() && n == total - 2) {
            return new NextQuestion("This role uses " + missing.get(0) + ". How would you get productive with it quickly, "
                    + "and what related experience can you draw on?", "SITUATIONAL");
        }
        // Rotate through distinct questions so the interview never repeats itself
        int slot = Math.max(0, n - 2 - Math.min(2, skills.size()));
        return FALLBACK_POOL.get(slot % FALLBACK_POOL.size());
    }

    private static final List<NextQuestion> FALLBACK_POOL = List.of(
            new NextQuestion("Imagine a key feature you own suddenly gets ten times more traffic. How would you find the "
                    + "bottleneck, and what would you change first?", "SITUATIONAL"),
            new NextQuestion("Describe a time you disagreed with a teammate on a technical decision. "
                    + "What was the situation, what did you do, and what was the result?", "BEHAVIORAL"),
            new NextQuestion("Tell me about a mistake or failed project. What happened, what did you learn, "
                    + "and what do you do differently now?", "BEHAVIORAL"));
}
