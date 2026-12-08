package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import com.hireai.entity.enums.EmploymentType;
import com.hireai.entity.enums.JobStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** A job posting. The recruiter writes a draft; the Job Agent fills in the structured fields. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "jobs", indexes = @Index(columnList = "status"))
public class Job extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recruiter_id", nullable = false)
    private User recruiter;

    @Column(nullable = false)
    private String title;

    private String department;
    private String location;
    private String salaryRange;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private EmploymentType employmentType = EmploymentType.FULL_TIME;

    private Integer experienceMin;
    private Integer experienceMax;

    /** What the recruiter typed. */
    @Column(columnDefinition = "TEXT")
    private String rawDescription;

    // ---- Job Agent output ----

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String seniority;

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> responsibilities = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> requiredSkills = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> niceToHaveSkills = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> screeningQuestions = new ArrayList<>();

    /** Non-inclusive wording the Job Agent flagged. */
    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> biasFlags = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobStatus status = JobStatus.PROCESSING;

    private boolean autoPublish = true;

    /** Minimum match score (0-100) for automatic shortlisting. */
    private int shortlistThreshold = 70;

    private Instant publishedAt;
}
