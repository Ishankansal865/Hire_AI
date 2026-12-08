package com.hireai.entity;

import com.hireai.entity.enums.InterviewStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Real-time AI interview for a shortlisted application. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "interviews")
public class Interview extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", unique = true, nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewStatus status = InterviewStatus.SCHEDULED;

    private int maxQuestions;
    private Instant startedAt;
    private Instant endedAt;

    @OneToMany(mappedBy = "interview", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequence ASC")
    private List<InterviewQuestion> questions = new ArrayList<>();

    public long answeredCount() {
        return questions.stream().filter(InterviewQuestion::isAnswered).count();
    }

    /** The latest question that has no answer yet, if any. */
    public InterviewQuestion openQuestion() {
        return questions.stream().filter(q -> !q.isAnswered()).reduce((a, b) -> b).orElse(null);
    }
}
