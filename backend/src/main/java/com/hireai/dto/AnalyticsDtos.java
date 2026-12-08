package com.hireai.dto;

import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.HiringDecision;
import com.hireai.entity.enums.JobStatus;

import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {

    private AnalyticsDtos() {}

    public record Totals(long jobs, long publishedJobs, long applications, long shortlisted,
                         long interviewsCompleted, long recommendedHires, long hired) {}

    public record TopCandidate(Long applicationId, String name, Double matchScore, Double interviewScore,
                               HiringDecision decision, ApplicationStatus status) {}

    public record JobStats(Long jobId, String title, JobStatus status, long applications, long shortlisted,
                           Double avgMatchScore, List<TopCandidate> topCandidates) {}

    public record SkillGap(String skill, long candidatesMissing) {}

    public record AgentPerformance(AgentName agent, long runs, long fallbackRuns, long failedRuns, Double avgLatencyMs) {}

    /** How many jobs/applications reached each step of the HireAI flow. */
    public record PipelineStage(String key, String label, String agent, long count) {}

    public record Dashboard(
            Totals totals,
            List<PipelineStage> pipeline,
            Map<ApplicationStatus, Long> funnel,
            Map<HiringDecision, Long> decisions,
            Double avgMatchScore,
            Double avgInterviewScore,
            Double shortlistRate,
            Double interviewCompletionRate,
            List<SkillGap> topSkillGaps,
            List<JobStats> jobs,
            List<AgentPerformance> agents,
            List<String> insights) {

        public Dashboard withInsights(List<String> insights) {
            return new Dashboard(totals, pipeline, funnel, decisions, avgMatchScore, avgInterviewScore, shortlistRate,
                    interviewCompletionRate, topSkillGaps, jobs, agents, insights);
        }
    }
}
