package com.hireai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.hireai.config.HireAiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/** Claude via the Anthropic Messages API (plain REST, no SDK lock-in). */
@Slf4j
@Component
public class AnthropicLlmClient implements LlmClient {

    private static final String API_VERSION = "2023-06-01";

    private final HireAiProperties.Llm config;
    private final RestClient restClient;

    private com.hireai.service.SettingsService settings;

    /** Lets administrators switch the AI model off at run time (Admin → Settings). */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setSettings(com.hireai.service.SettingsService settings) {
        this.settings = settings;
    }

    public AnthropicLlmClient(HireAiProperties properties) {
        this.config = properties.llm();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(config.timeoutSeconds() * 1000);
        this.restClient = RestClient.builder()
                .baseUrl(config.baseUrl())
                .requestFactory(factory)
                .defaultHeader("anthropic-version", API_VERSION)
                .build();
        log.info("LLM provider: anthropic, model={}, API key configured={}", config.model(), isConfigured());
    }

    @Override
    public boolean isAvailable() {
        return isConfigured() && (settings == null || settings.aiEnabled());
    }

    /** True when an API key is set, whether or not an administrator has switched the AI on. */
    @Override
    public boolean isConfigured() {
        return config.apiKey() != null && !config.apiKey().isBlank();
    }

    @Override
    public String modelName() {
        return config.model();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt, int maxTokens) {
        if (!isAvailable()) throw new LlmException("ANTHROPIC_API_KEY is not configured");
        Map<String, Object> body = Map.of(
                "model", config.model(),
                "max_tokens", Math.min(maxTokens, config.maxTokens() > 0 ? config.maxTokens() : maxTokens),
                "system", systemPrompt,
                "messages", List.of(Map.of("role", "user", "content", userPrompt)));
        try {
            JsonNode response = restClient.post()
                    .uri("/v1/messages")
                    .header("x-api-key", config.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null || !response.has("content")) {
                throw new LlmException("Empty response from Anthropic");
            }
            StringBuilder text = new StringBuilder();
            for (JsonNode block : response.get("content")) {
                if ("text".equals(block.path("type").asText())) text.append(block.path("text").asText());
            }
            return text.toString();
        } catch (RestClientException e) {
            throw new LlmException("Anthropic API call failed: " + e.getMessage(), e);
        }
    }
}
