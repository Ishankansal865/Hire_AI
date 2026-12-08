package com.hireai.agent.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireai.entity.AgentRun;
import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.AgentRunStatus;
import com.hireai.llm.JsonExtractor;
import com.hireai.llm.LlmClient;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Supplier;

/**
 * Common agent behaviour: call the LLM for structured JSON, validate it, and fall back to a
 * deterministic heuristic when the model is unavailable or returns garbage. Every run is
 * recorded in {@link AgentRun}. This keeps the whole hiring pipeline working even with no API key.
 */
@Slf4j
public abstract class BaseAgent {

    protected final LlmClient llm;
    protected final ObjectMapper mapper;
    private final AgentRunRecorder recorder;

    protected BaseAgent(LlmClient llm, ObjectMapper mapper, AgentRunRecorder recorder) {
        this.llm = llm;
        this.mapper = mapper;
        this.recorder = recorder;
    }

    public abstract AgentName name();

    protected <T> T callJson(String subjectType, Long subjectId, String systemPrompt, String userPrompt,
                             Class<T> type, Supplier<T> fallback) {
        long start = System.currentTimeMillis();
        AgentRun run = new AgentRun();
        run.setAgent(name());
        run.setSubjectType(subjectType);
        run.setSubjectId(subjectId);
        try {
            if (llm.isAvailable()) {
                try {
                    String raw = llm.complete(systemPrompt + JSON_RULES, userPrompt);
                    T result = mapper.readValue(JsonExtractor.extractObject(raw), type);
                    run.setStatus(AgentRunStatus.SUCCESS);
                    run.setUsedLlm(true);
                    run.setModel(llm.modelName());
                    return result;
                } catch (Exception e) {
                    log.warn("{} LLM call failed for {}#{}, using fallback: {}", name(), subjectType, subjectId, e.getMessage());
                    run.setErrorMessage(truncate(e.getMessage()));
                }
            }
            T result = fallback.get();
            run.setStatus(AgentRunStatus.FALLBACK);
            return result;
        } catch (RuntimeException e) {
            run.setStatus(AgentRunStatus.FAILED);
            run.setErrorMessage(truncate(e.getMessage()));
            throw e;
        } finally {
            run.setDurationMs(System.currentTimeMillis() - start);
            recorder.record(run);
        }
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > 990 ? s.substring(0, 990) : s;
    }

    private static final String JSON_RULES = """

            OUTPUT RULES: Respond with a single valid JSON object only. No markdown, no commentary.
            Use exactly the field names requested. Numbers must be plain numbers (no units or %).
            """;
}
