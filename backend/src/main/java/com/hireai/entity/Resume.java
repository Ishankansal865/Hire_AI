package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * An uploaded resume file plus the Resume Agent's structured analysis of it.
 * {@code analyzedAt} is null until the Resume Agent has run.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "resumes")
public class Resume extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private Candidate candidate;

    /** Name of the stored file on disk (random, not user-supplied). */
    @Column(nullable = false)
    private String storedFileName;

    private String originalFileName;

    @Column(columnDefinition = "TEXT")
    private String extractedText;

    // ---- Resume Agent output ----

    private String parsedName;
    private String email;
    private String phone;
    private String currentTitle;
    private Double totalExperienceYears;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> skills = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> education = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> experience = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> certifications = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> strengths = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> redFlags = new ArrayList<>();

    private Instant analyzedAt;

    public boolean isAnalyzed() {
        return analyzedAt != null;
    }
}
