package com.hireai.service;

import com.hireai.agent.MatchingAgent;
import com.hireai.agent.ResumeAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.MatchAssessment;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.dto.MatchingDtos.MatchView;
import com.hireai.dto.ResumeDtos.AnalyzerResult;
import com.hireai.dto.ResumeDtos.ResumeSummary;
import com.hireai.dto.ResumeDtos.ResumeView;
import com.hireai.entity.Application;
import com.hireai.entity.Candidate;
import com.hireai.entity.Job;
import com.hireai.entity.Resume;
import com.hireai.entity.enums.JobStatus;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.Role;
import com.hireai.exception.ApiException;
import com.hireai.repository.ApplicationRepository;
import com.hireai.repository.ResumeRepository;
import com.hireai.security.AuthUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.PathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 📄 Resume Agent step of the pipeline, plus the Resume Analyzer screens. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeService {

    private static final Set<String> ALLOWED = Set.of("pdf", "doc", "docx", "txt", "rtf", "odt");

    private final ApplicationRepository applications;
    private final ResumeRepository resumes;
    private final ResumeTextExtractor extractor;
    private final FileStorageService storage;
    private final ResumeAgent resumeAgent;
    private final MatchingAgent matchingAgent;
    private final JobService jobService;
    private final ApplicationEventPublisher events;

    /** Pipeline step: extract text → Resume Agent → save analysis → update candidate profile → trigger matching. */
    @Transactional
    public void analyze(Long applicationId) {
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application", applicationId));
        Resume resume = app.getResume();

        String text = extractor.extract(storage.resolve(resume.getStoredFileName()));
        if (text.isBlank()) throw new IllegalStateException("Resume contains no readable text");
        resume.setExtractedText(text);

        ResumeProfile p = resumeAgent.analyze(resume.getId(), text);
        resume.setParsedName(p.candidateName());
        resume.setEmail(p.email());
        resume.setPhone(p.phone());
        resume.setCurrentTitle(p.currentTitle());
        resume.setTotalExperienceYears(p.totalExperienceYears());
        resume.setSummary(p.summary());
        resume.setSkills(p.skills());
        resume.setEducation(p.education());
        resume.setExperience(p.experience());
        resume.setCertifications(p.certifications());
        resume.setStrengths(p.strengths());
        resume.setRedFlags(p.redFlags());
        resume.setAnalyzedAt(Instant.now());

        updateCandidateProfile(app.getCandidate(), p);

        app.setStatus(ApplicationStatus.RESUME_ANALYZED);
        log.info("Application {} resume analysed: {} skills, {} yrs", applicationId, p.skills().size(), p.totalExperienceYears());
        events.publishEvent(new PipelineEvents.ResumeAnalyzed(applicationId));
    }

    /** The candidate's profile always reflects their most recently analysed resume. */
    private void updateCandidateProfile(Candidate c, ResumeProfile p) {
        if (p.currentTitle() != null && !p.currentTitle().isBlank()) c.setHeadline(p.currentTitle());
        if (p.totalExperienceYears() != null && p.totalExperienceYears() > 0) c.setTotalExperienceYears(p.totalExperienceYears());
        if (p.summary() != null) c.setSummary(p.summary());
        if (p.skills() != null && !p.skills().isEmpty()) c.setSkills(new ArrayList<>(p.skills()));
        if ((c.getPhone() == null || c.getPhone().isBlank()) && p.phone() != null) c.setPhone(p.phone());
    }

    // ---------------- Resume Analyzer screens ----------------

    @Transactional(readOnly = true)
    public List<ResumeSummary> listForRecruiter(Long recruiterId, Long jobId) {
        List<Application> apps = jobId == null
                ? applications.findAnalyzedForRecruiter(recruiterId)
                : applications.findAnalyzedForRecruiterAndJob(recruiterId, jobId);
        return apps.stream().map(a -> {
            Resume r = a.getResume();
            return new ResumeSummary(r.getId(), a.getId(), a.getCandidate().getId(), a.getCandidate().getUser().getFullName(),
                    a.getJob().getId(), a.getJob().getTitle(), r.getOriginalFileName(), r.getCurrentTitle(),
                    r.getTotalExperienceYears(), r.getSkills(), r.getStrengths().size(), r.getRedFlags().size(),
                    a.getMatchScore(), r.getAnalyzedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public ResumeView view(Long resumeId, AuthUser user) {
        Resume r = findVisible(resumeId, user);
        if (!r.isAnalyzed()) throw ApiException.conflict("The Resume Agent has not analysed this resume yet");
        return ResumeView.from(r);
    }

    @Transactional(readOnly = true)
    public ApplicationService.ResumeFile file(Long resumeId, AuthUser user) {
        Resume r = findVisible(resumeId, user);
        return new ApplicationService.ResumeFile(new PathResource(storage.resolve(r.getStoredFileName())), r.getOriginalFileName());
    }

    /** Recruiters see resumes sent to their jobs; candidates see their own. */
    private Resume findVisible(Long resumeId, AuthUser user) {
        Resume r = resumes.findById(resumeId).orElseThrow(() -> ApiException.notFound("Resume", resumeId));
        boolean allowed = user.role() == Role.CANDIDATE
                ? r.getCandidate().getUser().getId().equals(user.id())
                : applications.findByResumeId(resumeId).stream().anyMatch(a -> a.getJob().getRecruiter().getId().equals(user.id()));
        if (!allowed) throw ApiException.forbidden("You cannot view this resume");
        return r;
    }

    /**
     * Standalone Resume Analyzer: runs the Resume Agent (and the Matching Agent if a job is given)
     * on an uploaded file without saving it or creating an application.
     */
    public AnalyzerResult analyzeUpload(MultipartFile file, Long jobId, AuthUser user) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Please upload a resume file");
        String name = file.getOriginalFilename() == null ? "resume" : file.getOriginalFilename();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED.contains(ext)) throw ApiException.badRequest("Unsupported resume type. Allowed: " + String.join(", ", ALLOWED));

        Job job = jobId == null ? null : jobForAnalyzer(jobId, user);
        String text;
        try {
            text = extractor.extract(file.getInputStream());
        } catch (IOException e) {
            throw ApiException.badRequest("Could not read the uploaded file");
        }
        if (text.isBlank()) throw ApiException.badRequest("No readable text found in this file (is it a scanned image?)");

        ResumeProfile profile = resumeAgent.analyze("RESUME_ANALYZER", user.id(), text);
        MatchView match = null;
        if (job != null) {
            MatchAssessment m = matchingAgent.assess("RESUME_ANALYZER", user.id(), job, profile);
            match = MatchView.from(m);
        }
        return new AnalyzerResult(ResumeView.from(profile, name), job == null ? null : job.getId(),
                job == null ? null : job.getTitle(), match, text.split("\\s+").length);
    }

    @Transactional(readOnly = true)
    public Job jobForAnalyzer(Long jobId, AuthUser user) {
        Job job = jobService.find(jobId);
        boolean own = user.role() != Role.CANDIDATE && job.getRecruiter().getId().equals(user.id());
        if (!own && job.getStatus() != JobStatus.PUBLISHED) throw ApiException.notFound("Job", jobId);
        // touch lazy collections while the transaction is open
        job.getRequiredSkills().size();
        job.getNiceToHaveSkills().size();
        return job;
    }
}
