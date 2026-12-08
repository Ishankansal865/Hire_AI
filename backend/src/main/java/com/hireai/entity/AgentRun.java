package com.hireai.entity;

import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.AgentRunStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Audit log of every agent execution. Feeds the "agent performance" analytics. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "agent_runs", indexes = @Index(columnList = "agent"))
public class AgentRun extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AgentName agent;

    private String subjectType;
    private Long subjectId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AgentRunStatus status;

    private boolean usedLlm;
    private String model;
    private long durationMs;

    @Column(length = 1000)
    private String errorMessage;
}
