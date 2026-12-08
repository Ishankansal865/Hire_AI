package com.hireai.agent.core;

import com.hireai.entity.AgentRun;
import com.hireai.repository.AgentRunRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Saves agent runs in their own transaction so the audit log survives business rollbacks. */
@Component
@RequiredArgsConstructor
public class AgentRunRecorder {

    private final AgentRunRepository repository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AgentRun run) {
        repository.save(run);
    }
}
