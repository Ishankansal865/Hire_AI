package com.hireai.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** One question the Interview Agent asked. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "interview_questions")
public class InterviewQuestion extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(name = "seq_no", nullable = false)
    private int sequence;

    /** INTRO, TECHNICAL, BEHAVIORAL, SITUATIONAL or CLOSING. */
    @Column(length = 20)
    private String category;

    @Column(name = "question_text", columnDefinition = "TEXT", nullable = false)
    private String text;

    private Instant askedAt;

    @OneToOne(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private InterviewAnswer answer;

    public boolean isAnswered() {
        return answer != null;
    }
}
