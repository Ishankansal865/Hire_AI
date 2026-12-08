package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.core.SkillDictionary;
import com.hireai.agent.model.JobEnhancement;
import com.hireai.entity.Job;
import com.hireai.entity.enums.AgentName;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 🤖 Job Agent — turns a recruiter's rough job post into a structured, inclusive,
 * publish-ready listing: clean description, skills taxonomy, responsibilities,
 * screening questions and bias/inclusivity flags.
 */
@Component
public class JobAgent extends BaseAgent {

    private static final String SYSTEM = """
            You are the Job Agent of HireAI, an expert technical recruiter and job-description writer.
            Rewrite the recruiter's draft into a clear, inclusive, well-structured job posting.
            Extract concrete skills. Flag any non-inclusive or biased wording (age, gender, culture-coded terms).
            Return JSON with fields:
            title (string), seniority (one of: Intern, Junior, Mid, Senior, Lead, Principal),
            summary (2 sentences), description (markdown, 150-300 words),
            responsibilities (array of 4-7 strings), requiredSkills (array of lowercase skill names),
            niceToHaveSkills (array), screeningQuestions (array of 3-5 questions), biasFlags (array; empty if none).
            """;

    private static final List<String> BIASED_TERMS = List.of(
            "rockstar", "ninja", "guru", "young", "energetic", "digital native", "native speaker",
            "manpower", "salesman", "he will", "she will", "aggressive", "culture fit", "recent graduate");

    public JobAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.JOB_AGENT;
    }

    public JobEnhancement enhance(Job job) {
        String prompt = """
                Title: %s
                Department: %s
                Location: %s
                Employment type: %s
                Experience: %s-%s years
                Skills given by recruiter: %s

                Recruiter draft:
                %s
                """.formatted(job.getTitle(), job.getDepartment(), job.getLocation(), job.getEmploymentType(),
                job.getExperienceMin(), job.getExperienceMax(), job.getRequiredSkills(), job.getRawDescription());

        JobEnhancement result = callJson("JOB", job.getId(), SYSTEM, prompt, JobEnhancement.class, () -> fallback(job));
        return mergeRecruiterSkills(job, result);
    }

    /** Recruiter-provided skills are authoritative; the agent can only add to them. */
    private JobEnhancement mergeRecruiterSkills(Job job, JobEnhancement e) {
        Set<String> skills = new LinkedHashSet<>();
        job.getRequiredSkills().forEach(s -> skills.add(SkillDictionary.normalize(s)));
        if (e.requiredSkills() != null) e.requiredSkills().forEach(s -> skills.add(SkillDictionary.normalize(s)));
        skills.remove("");
        return new JobEnhancement(
                orElse(e.title(), job.getTitle()), e.seniority(), e.summary(),
                orElse(e.description(), job.getRawDescription()),
                nonNull(e.responsibilities()), new ArrayList<>(skills), nonNull(e.niceToHaveSkills()),
                nonNull(e.screeningQuestions()), nonNull(e.biasFlags()));
    }

    private JobEnhancement fallback(Job job) {
        String raw = job.getRawDescription() == null ? "" : job.getRawDescription();
        List<String> skills = job.getRequiredSkills().isEmpty()
                ? SkillDictionary.extract(raw + " " + job.getTitle())
                : job.getRequiredSkills();

        List<String> responsibilities = Arrays.stream(raw.split("[\\n.•]"))
                .map(String::trim).map(s -> s.replaceFirst("^[-*]\\s*", ""))
                .filter(s -> s.length() > 15).limit(6).toList();

        List<String> questions = new ArrayList<>();
        skills.stream().limit(3).forEach(s ->
                questions.add("Describe a project where you used " + s + ". What was your specific contribution?"));
        questions.add("Why are you interested in the " + job.getTitle() + " role?");

        String lower = raw.toLowerCase(Locale.ROOT);
        List<String> flags = BIASED_TERMS.stream().filter(lower::contains)
                .map(t -> "Consider replacing \"" + t + "\" with more inclusive wording").toList();

        String firstSentence = raw.split("(?<=[.!?])\\s+")[0];
        return new JobEnhancement(job.getTitle(), seniorityFor(job.getExperienceMin()),
                firstSentence.length() > 300 ? firstSentence.substring(0, 300) : firstSentence,
                raw, responsibilities, skills, List.of(), questions, flags);
    }

    private static String seniorityFor(Integer minYears) {
        if (minYears == null) return "Mid";
        if (minYears <= 0) return "Junior";
        if (minYears <= 3) return "Mid";
        if (minYears <= 7) return "Senior";
        return "Lead";
    }

    private static String orElse(String v, String d) { return v == null || v.isBlank() ? d : v; }
    private static List<String> nonNull(List<String> l) { return l == null ? new ArrayList<>() : new ArrayList<>(l); }
}
