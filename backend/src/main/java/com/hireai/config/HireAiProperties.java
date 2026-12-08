package com.hireai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "hireai")
public record HireAiProperties(Jwt jwt, Storage storage, Llm llm, Pipeline pipeline, Cors cors, Mail mail, Admin admin) {

    public record Jwt(String secret, long expirationMinutes) {}

    public record Storage(String resumeDir) {}

    public record Llm(String provider, String apiKey, String model, String baseUrl,
                      int maxTokens, int timeoutSeconds) {}

    public record Pipeline(int defaultShortlistThreshold, int interviewMaxQuestions) {}

    public record Cors(List<String> allowedOrigins) {}

    /**
     * E-mail notifications. Sending is switched on by configuring an SMTP server (spring.mail.host);
     * without it HireAI only shows in-app notifications.
     *
     * @param from     sender shown in e-mails
     * @param appUrl   address of the frontend, used for links in e-mails
     * @param timeZone time zone used to write interview times in e-mails
     */
    public record Mail(String from, String appUrl, String timeZone) {}

    /** First administrator account, created on start-up when no administrator exists yet. */
    public record Admin(String email, String password, String fullName) {}
}
