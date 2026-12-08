package com.hireai.service;

import com.hireai.agent.MatchingAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.MatchAssessment;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.dto.MatchingDtos.MatchBoard;
import com.hireai.dto.MatchingDtos.MatchRow;
import com.hireai.dto.MatchingDtos.MatchView;
import com.hireai.entity.Application;
import com.hireai.entity.Job;
import com.hireai.entity.MatchResult;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.ApplicationRepository;
import com.hireai.repository.JobRepository;
import com.hireai.repository.MatchResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 🎯 Matching Agent → Match Ranking → Candidate Shortlisted */
@Slf4j
@Service
@RequiredArgsConstructor
public class MatchingService {

    private final ApplicationRepository applications;
    private final MatchResultRepository matches;
    private final MatchingAgent matchingAgent;
    private final JobRepository jobs;
    private final JobService jobService;
    private final ApplicationEventPublisher events;

    /** Pipeline step: score → save → re-rank the job → auto-shortlist above the threshold. */
    @Transactional
    public void match(Long applicationId) {
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application", applicationId));
        ResumeProfile resume = ResumeProfile.of(app.getResume());
        if (resume == null) throw new IllegalStateException("Resume not analysed yet");
        Job job = app.getJob();

        MatchAssessment m = matchingAgent.assess("APPLICATION", applicationId, job, resume);
        jobs.lockById(job.getId()); // held until commit, so concurrent matches for one job rank one at a time
        MatchResult r = matches.findByApplicationId(applicationId).orElseGet(MatchResult::new);
        r.setApplication(app);
        r.setOverallScore(m.overallScore());
        r.setSkillScore(m.skillScore());
        r.setExperienceScore(m.experienceScore());
        r.setSemanticScore(m.semanticScore());
        r.setMatchedSkills(m.matchedSkills());
        r.setMissingSkills(m.missingSkills());
        r.setRationale(m.rationale());
        matches.save(r);

        app.setMatchScore(m.overallScore());
        app.setStatus(ApplicationStatus.MATCHED);
        rerank(job.getId());

        if (m.overallScore() >= job.getShortlistThreshold()) {
            app.setStatus(ApplicationStatus.SHORTLISTED);
            events.publishEvent(new PipelineEvents.CandidateShortlisted(applicationId));
        }
        log.info("Application {} matched: score={} threshold={} → {}", applicationId, m.overallScore(),
                job.getShortlistThreshold(), app.getStatus());
    }

    /** 📊 Match Ranking — rank all scored applications of the job. */
    @Transactional
    public void rerank(Long jobId) {
        applications.flush();
        int rank = 1;
        for (Application a : applications.findRankedByJob(jobId)) {
            a.setRankInJob(a.getMatchScore() == null ? null : rank++);
        }
    }

    /** AI Matching board for one of the recruiter's jobs. */
    @Transactional(readOnly = true)
    public MatchBoard board(Long jobId, Long recruiterId) {
        Job job = jobService.findOwned(jobId, recruiterId);
        List<Application> ranked = applications.findRankedByJob(jobId);
        List<Long> ids = ranked.stream().map(Application::getId).toList();
        Map<Long, MatchResult> byApp = ids.isEmpty() ? Map.of() : matches.findByApplicationIdIn(ids).stream()
                .collect(Collectors.toMap(m -> m.getApplication().getId(), Function.identity()));
        List<MatchRow> rows = ranked.stream().map(a -> {
            MatchResult m = byApp.get(a.getId());
            return new MatchRow(a.getRankInJob(), a.getId(), a.getCandidate().getId(), a.getCandidate().getUser().getFullName(),
                    a.getStatus(), m != null && m.getOverallScore() >= job.getShortlistThreshold(), MatchView.from(m));
        }).toList();
        int pending = (int) rows.stream().filter(r -> r.match() == null).count();
        return new MatchBoard(job.getId(), job.getTitle(), job.getShortlistThreshold(), job.getRequiredSkills(),
                job.getNiceToHaveSkills(), rows.size(), pending, rows);
    }
}
