package com.hireai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.agent.core.AgentRunRecorder;
import com.hireai.agent.core.BaseAgent;
import com.hireai.agent.core.SkillDictionary;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.entity.enums.AgentName;
import com.hireai.llm.LlmClient;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 📄 Resume Agent — parses raw resume text into a structured candidate profile:
 * contact info, skills, experience, education, strengths and red flags (gaps, job hopping...).
 */
@Component
public class ResumeAgent extends BaseAgent {

    private static final int MAX_CHARS = 15_000;

    private static final String SYSTEM = """
            You are the Resume Agent of HireAI, an expert resume analyst.
            Extract a factual, structured profile from the resume text. Never invent data; use null if unknown.
            Return JSON with fields:
            candidateName, email, phone, currentTitle (strings),
            totalExperienceYears (number),
            skills (array of lowercase skill names, technical and soft),
            education (array of "Degree, Institution, Year"),
            experience (array of "Title @ Company (start-end): one-line impact"),
            certifications (array), summary (3 sentences, neutral tone),
            strengths (array of 3-5), redFlags (array: employment gaps, very short tenures, inconsistencies; empty if none).
            Ignore name, gender, age, photo, nationality for any judgement.
            """;

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("(\\+?\\d[\\d\\s()-]{8,}\\d)");
    private static final Pattern YEARS = Pattern.compile("(\\d{1,2}(?:\\.\\d)?)\\s*\\+?\\s*(?:years|yrs|year)", Pattern.CASE_INSENSITIVE);
    /** Employment date ranges such as "2019 - 2023", "Jan 2021 – Present", "2020 to now". */
    private static final Pattern DATE_RANGE = Pattern.compile(
            "((?:19|20)\\d{2})\\s*(?:-|–|—|to)\\s*(?:[A-Za-z]{3,9}\\.?\\s+)?((?:19|20)\\d{2}|present|current|now|till date|date)",
            Pattern.CASE_INSENSITIVE);

    public ResumeAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder runs) {
        super(llm, mapper, runs);
    }

    @Override
    public AgentName name() {
        return AgentName.RESUME_AGENT;
    }

    /** Pipeline use: analyse the resume attached to an application. */
    public ResumeProfile analyze(Long resumeId, String resumeText) {
        return analyze("RESUME", resumeId, resumeText);
    }

    public ResumeProfile analyze(String subjectType, Long subjectId, String resumeText) {
        String text = resumeText.length() > MAX_CHARS ? resumeText.substring(0, MAX_CHARS) : resumeText;
        ResumeProfile p = callJson(subjectType, subjectId, SYSTEM, "RESUME:\n" + text,
                ResumeProfile.class, () -> fallback(text));
        return normalize(p, text);
    }

    private ResumeProfile normalize(ResumeProfile p, String text) {
        Set<String> skills = new LinkedHashSet<>();
        if (p.skills() != null) p.skills().forEach(s -> skills.add(SkillDictionary.normalize(s)));
        skills.addAll(SkillDictionary.extract(text)); // deterministic safety net
        skills.remove("");
        return new ResumeProfile(p.candidateName(), p.email(), p.phone(), p.currentTitle(),
                p.totalExperienceYears() == null ? 0.0 : p.totalExperienceYears(),
                new ArrayList<>(skills), list(p.education()), list(p.experience()), list(p.certifications()),
                p.summary(), list(p.strengths()), list(p.redFlags()));
    }

    private ResumeProfile fallback(String text) {
        String name = Arrays.stream(text.split("\\R")).map(String::trim)
                .filter(l -> !l.isEmpty()).findFirst().orElse(null);
        if (name != null && name.length() > 60) name = null;

        double years = 0;
        Matcher m = YEARS.matcher(text);
        while (m.find()) years = Math.max(years, Double.parseDouble(m.group(1)));
        years = Math.max(years, yearsFromDateRanges(text));

        List<String> education = Arrays.stream(text.split("\\R"))
                .filter(l -> l.matches("(?i).*\\b(b\\.?tech|b\\.?e|bachelor|master|m\\.?tech|mba|ph\\.?d|b\\.?sc|m\\.?sc)\\b.*"))
                .map(String::trim).limit(4).toList();

        List<String> skills = SkillDictionary.extract(text);
        List<String> strengths = skills.stream().limit(4).map(s -> "Hands-on experience with " + s).toList();

        return new ResumeProfile(name, find(EMAIL, text), find(PHONE, text), null, years, skills,
                education, List.of(), List.of(),
                "Candidate with approximately %s years of experience; key skills: %s."
                        .formatted(years == 0 ? "unknown" : (int) years, String.join(", ", skills.stream().limit(6).toList())),
                strengths, List.of());
    }

    /**
     * Total experience from employment date ranges, merging overlapping periods so parallel roles
     * are not double-counted. Resumes often give only dates, never "N years".
     */
    static double yearsFromDateRanges(String text) {
        int now = java.time.Year.now().getValue();
        List<int[]> ranges = new ArrayList<>();
        Matcher m = DATE_RANGE.matcher(text);
        while (m.find()) {
            int start = Integer.parseInt(m.group(1));
            String endRaw = m.group(2).toLowerCase(Locale.ROOT);
            int end = endRaw.matches("\\d{4}") ? Integer.parseInt(endRaw) : now;
            if (start >= 1970 && end >= start && end <= now) ranges.add(new int[]{start, end});
        }
        if (ranges.isEmpty()) return 0;
        ranges.sort(Comparator.comparingInt(r -> r[0]));
        int total = 0, curStart = ranges.get(0)[0], curEnd = ranges.get(0)[1];
        for (int[] r : ranges.subList(1, ranges.size())) {
            if (r[0] <= curEnd) curEnd = Math.max(curEnd, r[1]);
            else { total += curEnd - curStart; curStart = r[0]; curEnd = r[1]; }
        }
        total += curEnd - curStart;
        return Math.min(total, 50);
    }

    private static String find(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group().trim() : null;
    }

    private static List<String> list(List<String> l) { return l == null ? new ArrayList<>() : new ArrayList<>(l); }
}
