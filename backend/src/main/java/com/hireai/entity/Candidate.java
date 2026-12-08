package com.hireai.entity;

import com.hireai.entity.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Candidate profile linked to a CANDIDATE user. The Resume Agent keeps it up to date
 * from the candidate's most recently analysed resume.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "candidates")
public class Candidate extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private User user;

    private String phone;

    /** Current job title, e.g. "Backend Engineer". */
    private String headline;

    private Double totalExperienceYears;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Convert(converter = StringListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<String> skills = new ArrayList<>();
}
