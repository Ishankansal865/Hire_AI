package com.hireai.dto;

import com.hireai.entity.InterviewQuestion;
import com.hireai.entity.enums.InterviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class InterviewDtos {

    private InterviewDtos() {}

    public record AnswerRequest(@NotBlank @Size(max = 10000) String answer) {}

    /** Live state of an interview, sent after every step (REST and WebSocket). */
    public record InterviewState(Long interviewId, InterviewStatus status, int questionNumber, int totalQuestions,
                                 String category, String currentQuestion, boolean completed) {}

    public record InterviewSummary(Long interviewId, Long applicationId, Long candidateId, String candidateName,
                                   Long jobId, String jobTitle, InterviewStatus status, int answered,
                                   int totalQuestions, Instant startedAt, Instant endedAt,
                                   Long evaluationId, Double overallScore) {}

    public record QuestionView(int sequence, String category, String question, String answer,
                               Instant askedAt, Instant answeredAt, Double score, String feedback) {
        public static QuestionView from(InterviewQuestion q) {
            var a = q.getAnswer();
            return new QuestionView(q.getSequence(), q.getCategory(), q.getText(),
                    a == null ? null : a.getContent(), q.getAskedAt(), a == null ? null : a.getAnsweredAt(),
                    a == null ? null : a.getScore(), a == null ? null : a.getFeedback());
        }
    }

    public record Transcript(Long interviewId, InterviewStatus status, String candidateName, String jobTitle,
                             List<QuestionView> questions) {}
}
