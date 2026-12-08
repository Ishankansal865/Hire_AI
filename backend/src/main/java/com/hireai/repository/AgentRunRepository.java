package com.hireai.repository;

import com.hireai.entity.AgentRun;
import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.AgentRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgentRunRepository extends JpaRepository<AgentRun, Long> {

    interface AgentStats {
        AgentName getAgent();
        long getTotalRuns();
        long getFallbackRuns();
        long getFailedRuns();
        Double getAvgDurationMs();
    }

    @Query("""
            select r.agent as agent,
                   count(r) as totalRuns,
                   sum(case when r.status = :fallback then 1 else 0 end) as fallbackRuns,
                   sum(case when r.status = :failed then 1 else 0 end) as failedRuns,
                   avg(r.durationMs) as avgDurationMs
            from AgentRun r group by r.agent
            """)
    List<AgentStats> aggregateStats(@Param("fallback") AgentRunStatus fallback, @Param("failed") AgentRunStatus failed);

    List<AgentRun> findTop25ByOrderByCreatedAtDesc();

    long countByStatus(AgentRunStatus status);

    default List<AgentStats> aggregateStats() {
        return aggregateStats(AgentRunStatus.FALLBACK, AgentRunStatus.FAILED);
    }
}
