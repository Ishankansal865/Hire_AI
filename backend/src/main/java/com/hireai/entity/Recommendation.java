package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import com.hireai.entity.enums.HiringDecision;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Recommendation Agent's hiring advice. The recruiter always makes the final call. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "recommendations")
public class Recommendation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", unique = true, nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HiringDecision decision;

    /** 0-1 */
    private double confidence;

    /** Match 35% + interview 65%. */
    private double compositeScore;

    @Column(columnDefinition = "TEXT")
    private String reasoning;

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> risks = new ArrayList<>();

    @Convert(converter = StringListConverter.class) @Column(columnDefinition = "TEXT")
    private List<String> nextSteps = new ArrayList<>();
}
