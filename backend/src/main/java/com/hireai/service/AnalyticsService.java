package com.hireai.service;

import com.hireai.agent.AnalyticsAgent;
import com.hireai.dto.AnalyticsDtos.*;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.HiringDecision;
import com.hireai.entity.enums.InterviewStatus;
import com.hireai.entity.enums.JobStatus;
import com.hireai.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 📊 Analytics Agent → Recruiter Dashboard. Numbers are computed here; the agent writes the insights. */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final Set<ApplicationStatus> PAST_SHORTLIST = EnumSet.of(
            ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEWING, ApplicationStatus.INTERVIEWED,
            ApplicationStatus.EVALUATED, ApplicationStatus.RECOMMENDED, ApplicationStatus.HIRED);
    private static final Set<ApplicationStatus> PAST_INTERVIEW = EnumSet.of(
            ApplicationStatus.INTERVIEWED, ApplicationStatus.EVALUATED, ApplicationStatus.RECOMMENDED, ApplicationStatus.HIRED);

    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final MatchResultRepository matches;
    private final InterviewRepository interviews;
    private final EvaluationRepository evaluations;
    private final RecommendationRepository recommendations;
    private final AgentRunRepository agentRuns;
    private final AnalyticsAgent analyticsAgent;

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long recruiterId, boolean withInsights) {
        Dashboard d = metrics(recruiterId);
        if (!withInsights) return d;
        return d.withInsights(analyticsAgent.insights(recruiterId, d));
    }

    private Dashboard metrics(Long recruiterId) {
        List<Job> myJobs = jobs.findByRecruiterIdOrderByCreatedAtDesc(recruiterId);
        List<Application> apps = applications.findAllForRecruiter(recruiterId);
        List<Long> ids = apps.stream().map(Application::getId).toList();

        Map<Long, MatchResult> matchMap = byApp(ids.isEmpty() ? List.of() : matches.findByApplicationIdIn(ids), m -> m.getApplication().getId());
        Map<Long, Interview> interviewMap = byApp(ids.isEmpty() ? List.of() : interviews.findByApplicationIdIn(ids), i -> i.getApplication().getId());
        Map<Long, Evaluation> evalMap = byApp(ids.isEmpty() ? List.of() : evaluations.findByApplicationIdIn(ids), e -> e.getApplication().getId());
        Map<Long, Recommendation> recMap = byApp(ids.isEmpty() ? List.of() : recommendations.findByApplicationIdIn(ids), r -> r.getApplication().getId());

        Map<ApplicationStatus, Long> funnel = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus s : ApplicationStatus.values()) funnel.put(s, 0L);
        apps.forEach(a -> funnel.merge(a.getStatus(), 1L, Long::sum));

        Map<HiringDecision, Long> decisions = new EnumMap<>(HiringDecision.class);
        for (HiringDecision d : HiringDecision.values()) decisions.put(d, 0L);
        recMap.values().forEach(r -> decisions.merge(r.getDecision(), 1L, Long::sum));

        long shortlisted = apps.stream().filter(a -> PAST_SHORTLIST.contains(a.getStatus()) || interviewMap.containsKey(a.getId())).count();
        long interviewed = apps.stream().filter(a -> PAST_INTERVIEW.contains(a.getStatus())
                || Optional.ofNullable(interviewMap.get(a.getId())).map(i -> i.getStatus() == InterviewStatus.COMPLETED).orElse(false)).count();
        long hired = funnel.get(ApplicationStatus.HIRED);
        long publishedJobs = myJobs.stream().filter(j -> j.getStatus() == JobStatus.PUBLISHED || j.getPublishedAt() != null).count();

        Totals totals = new Totals(myJobs.size(), myJobs.stream().filter(j -> j.getStatus() == JobStatus.PUBLISHED).count(),
                apps.size(), shortlisted, interviewed,
                decisions.get(HiringDecision.STRONG_HIRE) + decisions.get(HiringDecision.HIRE), hired);

        // How far jobs and applications have travelled through the HireAI flow
        List<PipelineStage> pipeline = List.of(
                new PipelineStage("jobs", "Create Job", null, myJobs.size()),
                new PipelineStage("published", "Job Published", "Job Agent", publishedJobs),
                new PipelineStage("applied", "Candidate Applies", null, apps.size()),
                new PipelineStage("resume", "Resume Analysis", "Resume Agent",
                        apps.stream().filter(a -> a.getResume().isAnalyzed()).count()),
                new PipelineStage("matched", "Match Ranking", "Matching Agent", matchMap.size()),
                new PipelineStage("shortlisted", "Candidate Shortlisted", null, shortlisted),
                new PipelineStage("interviewed", "Real-time AI Interview", "Interview Agent", interviewed),
                new PipelineStage("evaluated", "Interview Report", "Evaluation Agent", evalMap.size()),
                new PipelineStage("recommended", "Hiring Recommendation", "Recommendation Agent", recMap.size()),
                new PipelineStage("hired", "Hired", null, hired));

        Map<String, Long> gapCounts = matchMap.values().stream().flatMap(m -> m.getMissingSkills().stream())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        List<SkillGap> gaps = gapCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8)
                .map(e -> new SkillGap(e.getKey(), e.getValue())).toList();

        Map<Long, List<Application>> byJob = apps.stream().collect(Collectors.groupingBy(a -> a.getJob().getId()));
        List<JobStats> jobStats = myJobs.stream().map(j -> {
            List<Application> ja = byJob.getOrDefault(j.getId(), List.of());
            List<TopCandidate> top = ja.stream().filter(a -> a.getMatchScore() != null)
                    .sorted(Comparator.comparingDouble((Application a) -> composite(a, evalMap)).reversed())
                    .limit(5)
                    .map(a -> new TopCandidate(a.getId(), a.getCandidate().getUser().getFullName(), a.getMatchScore(),
                            Optional.ofNullable(evalMap.get(a.getId())).map(Evaluation::getOverallScore).orElse(null),
                            Optional.ofNullable(recMap.get(a.getId())).map(Recommendation::getDecision).orElse(null),
                            a.getStatus()))
                    .toList();
            return new JobStats(j.getId(), j.getTitle(), j.getStatus(), ja.size(),
                    ja.stream().filter(a -> PAST_SHORTLIST.contains(a.getStatus()) || interviewMap.containsKey(a.getId())).count(),
                    avg(ja.stream().map(Application::getMatchScore).filter(Objects::nonNull).toList()), top);
        }).toList();

        List<AgentPerformance> agents = agentRuns.aggregateStats().stream()
                .map(s -> new AgentPerformance(s.getAgent(), s.getTotalRuns(), s.getFallbackRuns(), s.getFailedRuns(),
                        s.getAvgDurationMs() == null ? null : Math.round(s.getAvgDurationMs() * 10) / 10.0))
                .toList();

        return new Dashboard(totals, pipeline, funnel, decisions,
                avg(matchMap.values().stream().map(MatchResult::getOverallScore).toList()),
                avg(evalMap.values().stream().map(Evaluation::getOverallScore).toList()),
                apps.isEmpty() ? null : ratio(shortlisted, apps.size()),
                shortlisted == 0 ? null : ratio(interviewed, shortlisted),
                gaps, jobStats, agents, List.of());
    }

    private static <T> Map<Long, T> byApp(List<T> list, Function<T, Long> key) {
        return list.stream().collect(Collectors.toMap(key, Function.identity(), (a, b) -> a));
    }

    private static double composite(Application a, Map<Long, Evaluation> evals) {
        Evaluation e = evals.get(a.getId());
        return e == null ? a.getMatchScore() * 0.35 : a.getMatchScore() * 0.35 + e.getOverallScore() * 0.65;
    }

    private static Double avg(List<Double> values) {
        if (values.isEmpty()) return null;
        return Math.round(values.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 10) / 10.0;
    }

    private static double ratio(long a, long b) {
        return Math.round((double) a / b * 1000) / 1000.0;
    }
}
