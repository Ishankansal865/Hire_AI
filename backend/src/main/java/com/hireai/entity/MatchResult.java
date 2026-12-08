package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Matching Agent output for one application: skills 55% + experience 25% + semantic fit 20%. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "match_results")
public class MatchResult extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", unique = true, nullable = false)
    private Application application;

    private double overallScore;
    private double skillScore;
    private double experienceScore;
    private double semanticScore;

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> matchedSkills = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> missingSkills = new ArrayList<>();

    @Column(columnDefinition = "TEXT")
    private String rationale;
}
