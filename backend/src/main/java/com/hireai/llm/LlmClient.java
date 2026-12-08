package com.hireai.llm;

/**
 * Provider-agnostic LLM interface. Every agent talks to the model only through this,
 * so switching to another provider means writing one new implementation.
 */
public interface LlmClient {

    /** False when no API key is configured; agents then use deterministic fallbacks. */
    boolean isAvailable();

    /** True when credentials are configured (an administrator may still have switched the AI off). */
    default boolean isConfigured() {
        return isAvailable();
    }

    String complete(String systemPrompt, String userPrompt, int maxTokens);

    default String complete(String systemPrompt, String userPrompt) {
        return complete(systemPrompt, userPrompt, 2048);
    }

    String modelName();
}
