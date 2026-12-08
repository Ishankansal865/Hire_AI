package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Evaluation Agent's interview report. Rubric: technical 40%, problem solving 25%,
 * communication 20%, culture fit 15%. Per-question scores live on {@link InterviewAnswer}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "evaluations")
public class Evaluation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", unique = true, nullable = false)
    private Interview interview;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", unique = true, nullable = false)
    private Application application;

    private double overallScore;
    private double technicalScore;
    private double communicationScore;
    private double problemSolvingScore;
    private double cultureFitScore;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> strengths = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> weaknesses = new ArrayList<>();
}
