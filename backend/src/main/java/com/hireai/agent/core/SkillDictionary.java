package com.hireai.agent.core;

import java.util.*;
import java.util.regex.Pattern;

/** Keyword-based skill extraction used by heuristic fallbacks and for deterministic matching. */
public final class SkillDictionary {

    private SkillDictionary() {}

    private static final List<String> SKILLS = List.of(
            "java", "spring boot", "spring", "hibernate", "kotlin", "scala", "python", "django", "flask", "fastapi",
            "javascript", "typescript", "react", "angular", "vue", "next.js", "node.js", "express", "html", "css",
            "c++", "c#", ".net", "go", "golang", "rust", "php", "laravel", "ruby", "rails", "swift", "android", "ios",
            "sql", "mysql", "postgresql", "mongodb", "redis", "elasticsearch", "cassandra", "dynamodb", "oracle",
            "kafka", "rabbitmq", "microservices", "rest", "graphql", "grpc",
            "aws", "azure", "gcp", "docker", "kubernetes", "terraform", "jenkins", "ci/cd", "git", "linux",
            "machine learning", "deep learning", "nlp", "llm", "pytorch", "tensorflow", "pandas", "numpy",
            "data analysis", "tableau", "power bi", "excel", "spark", "hadoop", "airflow",
            "junit", "selenium", "testing", "agile", "scrum", "system design", "leadership", "communication",
            "figma", "product management", "sales", "marketing", "seo", "recruiting");

    private static final Map<String, Pattern> PATTERNS = new LinkedHashMap<>();

    /**
     * Common alternative spellings and abbreviations recruiters see in resumes, mapped to the canonical
     * skill name. Each alias is matched as a whole word, case-insensitively.
     */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("k8s", "kubernetes"),
            Map.entry("postgres", "postgresql"),
            Map.entry("springboot", "spring boot"),
            Map.entry("spring-boot", "spring boot"),
            Map.entry("reactjs", "react"),
            Map.entry("react.js", "react"),
            Map.entry("vuejs", "vue"),
            Map.entry("angularjs", "angular"),
            Map.entry("nodejs", "node.js"),
            Map.entry("node js", "node.js"),
            Map.entry("html5", "html"),
            Map.entry("css3", "css"),
            Map.entry("scss", "css"),
            Map.entry("js", "javascript"),
            Map.entry("es6", "javascript"),
            Map.entry("ts", "typescript"),
            Map.entry("amazon web services", "aws"),
            Map.entry("google cloud", "gcp"),
            Map.entry("microsoft azure", "azure"),
            Map.entry("github", "git"),
            Map.entry("gitlab", "git"),
            Map.entry("continuous integration", "ci/cd"),
            Map.entry("continuous delivery", "ci/cd"),
            Map.entry("ml", "machine learning"),
            Map.entry("search engine optimisation", "seo"),
            Map.entry("search engine optimization", "seo"),
            Map.entry("ms excel", "excel"),
            Map.entry("microsoft excel", "excel"),
            Map.entry("powerbi", "power bi"),
            Map.entry("product roadmap", "product management"),
            Map.entry("golang", "go"));

    private static final Map<Pattern, String> ALIAS_PATTERNS = new LinkedHashMap<>();

    static {
        for (String s : SKILLS) {
            PATTERNS.put(s, Pattern.compile("(?<![a-z0-9])" + Pattern.quote(s) + "(?![a-z0-9+#])", Pattern.CASE_INSENSITIVE));
        }
        ALIASES.forEach((alias, canonical) -> ALIAS_PATTERNS.put(
                Pattern.compile("(?<![a-z0-9])" + Pattern.quote(alias) + "(?![a-z0-9+#])", Pattern.CASE_INSENSITIVE), canonical));
    }

    public static List<String> extract(String text) {
        if (text == null || text.isBlank()) return new ArrayList<>();
        Set<String> found = new LinkedHashSet<>();
        PATTERNS.forEach((skill, pattern) -> {
            if (pattern.matcher(text).find()) found.add(skill);
        });
        ALIAS_PATTERNS.forEach((pattern, skill) -> {
            if (pattern.matcher(text).find()) found.add(skill);
        });
        // "spring" is implied by "spring boot"; keep the more specific term only
        if (found.contains("spring boot")) found.remove("spring");
        return new ArrayList<>(found);
    }

    public static String normalize(String skill) {
        return skill == null ? "" : skill.trim().toLowerCase(Locale.ROOT);
    }

    /** True if candidate skill list covers the required skill (case-insensitive, substring tolerant). */
    public static boolean covers(Collection<String> candidateSkills, String required) {
        String r = normalize(required);
        for (String c : candidateSkills) {
            String n = normalize(c);
            if (n.equals(r) || n.contains(r) || r.contains(n) && n.length() > 2) return true;
        }
        return false;
    }
}
