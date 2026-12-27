package com.hireai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Walks the complete HireAI flow end-to-end with the LLM disabled (heuristic fallbacks):
 * recruiter → job agent → publish → apply → resume → match → shortlist → interview → evaluation
 * → recommendation → analytics dashboard.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HiringFlowIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void fullHiringPipeline() throws Exception {
        String recruiter = register("RECRUITER");

        // 1. Recruiter creates job → Job Agent → Published
        JsonNode job = call(post("/api/jobs").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of(
                "title", "Senior Java Backend Engineer",
                "location", "Bengaluru",
                "experienceMin", 3, "experienceMax", 8,
                "description", "We are looking for a backend engineer to build scalable microservices with Java and Spring Boot. "
                        + "You will design REST APIs, work with PostgreSQL and deploy with Docker on AWS.",
                "requiredSkills", new String[]{"java", "spring boot", "postgresql", "docker"}))), recruiter, 202);
        long jobId = job.get("id").asLong();
        await().atMost(Duration.ofSeconds(20)).until(() ->
                "PUBLISHED".equals(call(get("/api/jobs/" + jobId), recruiter, 200).get("status").asText()));
        assertThat(call(get("/api/jobs/public/" + jobId), null, 200).get("screeningQuestions").size()).isGreaterThan(0);

        // 2. Strong + weak candidates apply → Resume Agent → Matching Agent → Ranking
        String strong = register("CANDIDATE");
        String weak = register("CANDIDATE");
        long strongApp = apply(jobId, strong, """
                Priya Sharma
                priya@example.com | +91 98765 43210
                Senior Software Engineer with 6 years of experience.
                Skills: Java, Spring Boot, PostgreSQL, Docker, Kubernetes, AWS, Kafka, microservices
                B.Tech Computer Science, IIT Delhi, 2018
                """);
        long weakApp = apply(jobId, weak, """
                Rahul Verma
                rahul@example.com
                Graphic designer, 1 year of experience with Figma and marketing campaigns.
                """);

        await().atMost(Duration.ofSeconds(30)).until(() -> "SHORTLISTED".equals(appStatus(strongApp, recruiter)));
        await().atMost(Duration.ofSeconds(30)).until(() -> "MATCHED".equals(appStatus(weakApp, recruiter)));

        JsonNode ranked = call(get("/api/jobs/" + jobId + "/applications"), recruiter, 200);
        assertThat(ranked.get(0).get("applicationId").asLong()).isEqualTo(strongApp);
        assertThat(ranked.get(0).get("rank").asInt()).isEqualTo(1);

        // 3. Interview session is created for the shortlisted candidate
        await().atMost(Duration.ofSeconds(20)).until(() ->
                !call(get("/api/applications/mine"), strong, 200).get(0).path("interviewId").isNull());
        long interviewId = call(get("/api/applications/mine"), strong, 200).get(0).get("interviewId").asLong();

        // 4. Real-time AI interview (REST transport)
        JsonNode state = call(post("/api/interviews/" + interviewId + "/start"), strong, 200);
        int guard = 0;
        while (!state.get("completed").asBoolean() && guard++ < 20) {
            assertThat(state.get("currentQuestion").asText()).isNotBlank();
            state = call(post("/api/interviews/" + interviewId + "/answers").contentType(MediaType.APPLICATION_JSON)
                    .content(mapper.writeValueAsString(Map.of("answer",
                            "In my last project the situation was a slow java and spring boot service backed by postgresql. "
                                    + "I decided to profile queries, add indexes and caching, and containerise with docker. "
                                    + "The result was a 60 percent latency reduction and I learned to measure before optimising. "
                                    + "I collaborated closely with the team and documented trade-offs for future maintainers."))),
                    strong, 200);
        }
        assertThat(state.get("completed").asBoolean()).isTrue();

        // 5. Evaluation Agent → Report, Recommendation Agent → Decision
        await().atMost(Duration.ofSeconds(30)).until(() -> "RECOMMENDED".equals(appStatus(strongApp, recruiter)));
        JsonNode detail = call(get("/api/applications/" + strongApp), recruiter, 200);
        assertThat(detail.get("resume").get("skills").toString()).contains("java");
        assertThat(detail.get("match").get("overallScore").asDouble()).isGreaterThanOrEqualTo(70);
        assertThat(detail.get("evaluation").get("overallScore").asDouble()).isGreaterThan(0);
        assertThat(detail.get("recommendation").get("decision").asText()).isNotBlank();
        assertThat(detail.get("timeline").get(6).get("state").asText()).isEqualTo("DONE");

        JsonNode transcript = call(get("/api/interviews/" + interviewId + "/transcript"), recruiter, 200);
        assertThat(transcript.get("questions").size()).isEqualTo(6);
        assertThat(transcript.get("questions").get(0).get("score").isNull()).isFalse();
        // No activity was reported for these answers: shown as not recorded, never as suspicious
        assertThat(transcript.get("questions").get(0).get("integrity").get("recorded").asBoolean()).isFalse();
        assertThat(transcript.get("questions").get(0).get("integrity").get("signals").size()).isZero();

        // Recruiter screens: candidates, resume analyzer, AI matching, evaluations
        assertThat(call(get("/api/candidates"), recruiter, 200).size()).isEqualTo(2);
        assertThat(call(get("/api/resumes"), recruiter, 200).size()).isEqualTo(2);
        JsonNode board = call(get("/api/matching/jobs/" + jobId), recruiter, 200);
        assertThat(board.get("rows").get(0).get("applicationId").asLong()).isEqualTo(strongApp);
        JsonNode evals = call(get("/api/evaluations"), recruiter, 200);
        assertThat(evals.size()).isEqualTo(1);
        assertThat(call(get("/api/evaluations/" + evals.get(0).get("evaluationId").asLong()), recruiter, 200)
                .get("questions").size()).isEqualTo(6);

        // 6. Analytics Agent → Recruiter Dashboard
        JsonNode dash = call(get("/api/analytics/dashboard?insights=true"), recruiter, 200);
        assertThat(dash.get("pipeline").size()).isEqualTo(10);
        assertThat(dash.get("totals").get("applications").asInt()).isEqualTo(2);
        assertThat(dash.get("totals").get("interviewsCompleted").asInt()).isEqualTo(1);
        assertThat(dash.get("insights").size()).isGreaterThan(0);
        assertThat(dash.get("agents").size()).isGreaterThanOrEqualTo(6);

        // Security: candidates cannot see recruiter views
        mvc.perform(get("/api/jobs/" + jobId + "/applications").header("Authorization", "Bearer " + strong))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------------------

    private String register(String role) throws Exception {
        JsonNode res = call(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of(
                "email", UUID.randomUUID() + "@test.com", "password", "password123",
                "fullName", role + " user", "role", role))), null, 201);
        return res.get("token").asText();
    }

    private long apply(long jobId, String token, String resume) throws Exception {
        MockMultipartFile file = new MockMultipartFile("resume", "resume.txt", "text/plain", resume.getBytes());
        return call(multipart("/api/jobs/" + jobId + "/applications").file(file), token, 202).get("applicationId").asLong();
    }

    private String appStatus(long appId, String recruiter) throws Exception {
        return call(get("/api/applications/" + appId), recruiter, 200).get("status").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, String token, int expected) throws Exception {
        if (token != null) req.header("Authorization", "Bearer " + token);
        var result = mvc.perform(req).andExpect(status().is(expected)).andReturn();
        String body = result.getResponse().getContentAsString();
        return body.isBlank() ? mapper.createObjectNode() : mapper.readTree(body);
    }
}
