package com.hireai.service;

import com.hireai.agent.event.PipelineEvents;
import com.hireai.dto.ApplicationDtos.*;
import com.hireai.dto.EvaluationDtos.EvaluationView;
import com.hireai.dto.EvaluationDtos.RecommendationView;
import com.hireai.dto.MatchingDtos.MatchView;
import com.hireai.dto.ResumeDtos.ResumeView;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.JobStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 👨‍🎓 Candidate Applies → pipeline, plus the recruiter's human decisions. */
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private static final Set<ApplicationStatus> SHORTLISTABLE =
            EnumSet.of(ApplicationStatus.RESUME_ANALYZED, ApplicationStatus.MATCHED, ApplicationStatus.REJECTED);

    private final ApplicationRepository applications;
    private final ResumeRepository resumes;
    private final MatchResultRepository matches;
    private final InterviewRepository interviews;
    private final EvaluationRepository evaluations;
    private final RecommendationRepository recommendations;
    private final CandidateService candidateService;
    private final JobService jobService;
    private final FileStorageService storage;
    private final PipelineTimeline timeline;
    private final ApplicationEventPublisher events;

    // ---------------- Candidate ----------------

    @Transactional
    public CandidateApplicationView apply(Long jobId, Long userId, MultipartFile file, String coverLetter) {
        Job job = jobService.find(jobId);
        if (job.getStatus() != JobStatus.PUBLISHED) throw ApiException.badRequest("This job is not accepting applications");
        Candidate candidate = candidateService.forUser(userId);
        if (applications.existsByJobIdAndCandidateId(jobId, candidate.getId())) {
            throw ApiException.conflict("You have already applied to this job");
        }

        Resume resume = new Resume();
        resume.setCandidate(candidate);
        resume.setStoredFileName(storage.store(file));
        resume.setOriginalFileName(file.getOriginalFilename());
        resumes.save(resume);

        Application app = new Application();
        app.setJob(job);
        app.setCandidate(candidate);
        app.setResume(resume);
        app.setCoverLetter(coverLetter == null || coverLetter.isBlank() ? null : coverLetter.trim());
        applications.save(app);

        events.publishEvent(new PipelineEvents.ApplicationSubmitted(app.getId()));
        return candidateView(app);
    }

    @Transactional(readOnly = true)
    public List<CandidateApplicationView> listForCandidate(Long userId) {
        Candidate candidate = candidateService.forUserReadOnly(userId);
        if (candidate == null) return List.of();
        return applications.findByCandidateIdOrderByCreatedAtDesc(candidate.getId()).stream().map(this::candidateView).toList();
    }

    private CandidateApplicationView candidateView(Application a) {
        Interview i = a.getId() == null ? null : interviews.findByApplicationId(a.getId()).orElse(null);
        return new CandidateApplicationView(a.getId(), a.getJob().getId(), a.getJob().getTitle(),
                a.getJob().getRecruiter().getCompany(), a.getStatus(), i == null ? null : i.getId(),
                i == null ? null : i.getStatus(), timelineFor(a, i), a.getCreatedAt());
    }

    // ---------------- Recruiter ----------------

    /** 🎯 Match Ranking for a job. */
    @Transactional(readOnly = true)
    public List<RankedCandidate> rankedForJob(Long jobId, Long recruiterId) {
        jobService.findOwned(jobId, recruiterId);
        return toRanked(applications.findRankedByJob(jobId));
    }

    public List<RankedCandidate> toRanked(List<Application> apps) {
        List<Long> ids = apps.stream().map(Application::getId).toList();
        Map<Long, Evaluation> evalMap = ids.isEmpty() ? Map.of() : evaluations.findByApplicationIdIn(ids).stream()
                .collect(Collectors.toMap(e -> e.getApplication().getId(), Function.identity()));
        Map<Long, Recommendation> recMap = ids.isEmpty() ? Map.of() : recommendations.findByApplicationIdIn(ids).stream()
                .collect(Collectors.toMap(r -> r.getApplication().getId(), Function.identity()));
        return apps.stream().map(a -> {
            Evaluation e = evalMap.get(a.getId());
            Recommendation r = recMap.get(a.getId());
            User u = a.getCandidate().getUser();
            return new RankedCandidate(a.getId(), a.getCandidate().getId(), a.getRankInJob(), u.getFullName(), u.getEmail(),
                    a.getStatus(), a.getMatchScore(), e == null ? null : e.getOverallScore(),
                    r == null ? null : r.getDecision(), a.getCreatedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationDetail detail(Long applicationId, Long recruiterId) {
        return detailOf(findOwned(applicationId, recruiterId));
    }

    private ApplicationDetail detailOf(Application a) {
        Long id = a.getId();
        MatchResult m = matches.findByApplicationId(id).orElse(null);
        Interview i = interviews.findByApplicationId(id).orElse(null);
        Evaluation e = evaluations.findByApplicationId(id).orElse(null);
        Recommendation r = recommendations.findByApplicationId(id).orElse(null);
        User u = a.getCandidate().getUser();
        return new ApplicationDetail(id, a.getJob().getId(), a.getJob().getTitle(), a.getCandidate().getId(),
                u.getFullName(), u.getEmail(), a.getStatus(), a.getRankInJob(), a.getJob().getShortlistThreshold(),
                a.getCoverLetter(), a.getResume().getId(), a.getResume().getOriginalFileName(),
                i == null ? null : i.getId(), i == null ? null : i.getStatus(), e == null ? null : e.getId(),
                ResumeView.from(a.getResume()), MatchView.from(m), EvaluationView.from(e), RecommendationView.from(r),
                timeline.build(a, m, i, e, r), a.getPipelineError(), a.getCreatedAt());
    }

    private List<TimelineStep> timelineFor(Application a, Interview i) {
        Long id = a.getId();
        return timeline.build(a, matches.findByApplicationId(id).orElse(null), i,
                evaluations.findByApplicationId(id).orElse(null), recommendations.findByApplicationId(id).orElse(null));
    }

    @Transactional(readOnly = true)
    public ResumeFile resumeFile(Long applicationId, Long recruiterId) {
        Resume r = findOwned(applicationId, recruiterId).getResume();
        return new ResumeFile(new PathResource(storage.resolve(r.getStoredFileName())), r.getOriginalFileName());
    }

    public record ResumeFile(Resource resource, String fileName) {}

    /** Recruiter override: shortlist a candidate below the automatic threshold. */
    @Transactional
    public ApplicationDetail shortlist(Long applicationId, Long recruiterId) {
        Application a = findOwned(applicationId, recruiterId);
        if (!SHORTLISTABLE.contains(a.getStatus())) throw ApiException.conflict("Cannot shortlist from status " + a.getStatus());
        if (interviews.findByApplicationId(applicationId).isPresent()) throw ApiException.conflict("An interview already exists for this candidate");
        a.setStatus(ApplicationStatus.SHORTLISTED);
        events.publishEvent(new PipelineEvents.CandidateShortlisted(applicationId));
        return detailOf(a);
    }

    @Transactional
    public ApplicationDetail reject(Long applicationId, Long recruiterId) {
        Application a = findOwned(applicationId, recruiterId);
        if (a.getStatus() == ApplicationStatus.HIRED) throw ApiException.conflict("Candidate already hired");
        a.setStatus(ApplicationStatus.REJECTED);
        events.publishEvent(new PipelineEvents.DecisionMade(applicationId, ApplicationStatus.REJECTED));
        return detailOf(a);
    }

    /** Final human decision — the AI only recommends. */
    @Transactional
    public ApplicationDetail hire(Long applicationId, Long recruiterId) {
        Application a = findOwned(applicationId, recruiterId);
        if (a.getStatus() != ApplicationStatus.RECOMMENDED && a.getStatus() != ApplicationStatus.EVALUATED) {
            throw ApiException.conflict("Candidate must finish the interview pipeline first");
        }
        a.setStatus(ApplicationStatus.HIRED);
        events.publishEvent(new PipelineEvents.DecisionMade(applicationId, ApplicationStatus.HIRED));
        return detailOf(a);
    }

    /** Re-run the pipeline from the resume step (e.g. after an agent failure). */
    @Transactional
    public ApplicationDetail reprocess(Long applicationId, Long recruiterId) {
        Application a = findOwned(applicationId, recruiterId);
        if (interviews.findByApplicationId(applicationId).isPresent()) {
            throw ApiException.conflict("The interview has already been scheduled; the resume and match can no longer be re-run");
        }
        a.setPipelineError(null);
        a.setStatus(ApplicationStatus.SUBMITTED);
        events.publishEvent(new PipelineEvents.ApplicationSubmitted(applicationId));
        return detailOf(a);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPipelineError(Long applicationId, String message) {
        applications.findById(applicationId).ifPresent(a ->
                a.setPipelineError(message == null ? "Unknown error" : message.length() > 490 ? message.substring(0, 490) : message));
    }

    public Application find(Long applicationId) {
        return applications.findById(applicationId).orElseThrow(() -> ApiException.notFound("Application", applicationId));
    }

    public Application findOwned(Long applicationId, Long recruiterId) {
        Application a = find(applicationId);
        if (!a.getJob().getRecruiter().getId().equals(recruiterId)) throw ApiException.forbidden("Not your job");
        return a;
    }
}
