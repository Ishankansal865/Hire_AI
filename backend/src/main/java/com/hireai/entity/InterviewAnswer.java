package com.hireai.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** The candidate's answer to one interview question, scored later by the Evaluation Agent. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "interview_answers")
public class InterviewAnswer extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", unique = true, nullable = false)
    private InterviewQuestion question;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    private Instant answeredAt;

    /** 0-10, set by the Evaluation Agent. */
    private Double score;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    // How the answer was given, reported by the candidate's browser. Null when nothing was reported.
    private Integer pasteCount;
    private Integer pastedChars;
    private Integer leaveCount;
    private Integer awaySeconds;
    private Boolean voiceUsed;
}
