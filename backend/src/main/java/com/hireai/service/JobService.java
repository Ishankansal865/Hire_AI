package com.hireai.service;

import com.hireai.agent.JobAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.JobEnhancement;
import com.hireai.config.HireAiProperties;
import com.hireai.dto.JobDtos.CreateJobRequest;
import com.hireai.dto.JobDtos.JobResponse;
import com.hireai.entity.Job;
import com.hireai.entity.enums.JobStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.JobRepository;
import com.hireai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 👨‍💼 Recruiter → Create Job → 🤖 Job Agent → Job Published */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository jobs;
    private final UserRepository users;
    private final JobAgent jobAgent;
    private final ApplicationEventPublisher events;
    private final HireAiProperties properties;
    private final SettingsService settings;

    @Transactional
    public JobResponse create(Long recruiterId, CreateJobRequest req) {
        if (req.experienceMin() != null && req.experienceMax() != null && req.experienceMin() > req.experienceMax()) {
            throw ApiException.badRequest("Minimum experience cannot be greater than maximum experience");
        }
        Job job = new Job();
        job.setRecruiter(users.getReferenceById(recruiterId));
        job.setTitle(req.title().trim());
        job.setDepartment(req.department());
        job.setLocation(req.location());
        job.setSalaryRange(req.salaryRange());
        if (req.employmentType() != null) job.setEmploymentType(req.employmentType());
        job.setExperienceMin(req.experienceMin());
        job.setExperienceMax(req.experienceMax());
        job.setRawDescription(req.description());
        job.setDescription(req.description());
        job.setRequiredSkills(req.requiredSkills() == null ? new ArrayList<>() : new ArrayList<>(req.requiredSkills()));
        job.setAutoPublish(req.autoPublish() == null || req.autoPublish());
        job.setShortlistThreshold(req.shortlistThreshold() != null
                ? req.shortlistThreshold() : settings.defaultShortlistThreshold());
        job.setStatus(JobStatus.PROCESSING);
        jobs.save(job);
        events.publishEvent(new PipelineEvents.JobCreated(job.getId()));
        return JobResponse.from(job);
    }

    /** Pipeline step: run the Job Agent, then publish (or hold for the recruiter's review). */
    @Transactional
    public void runJobAgent(Long jobId) {
        Job job = find(jobId);
        JobEnhancement e = jobAgent.enhance(job);
        job.setTitle(e.title());
        job.setSeniority(e.seniority());
        job.setSummary(e.summary());
        job.setDescription(e.description());
        job.setResponsibilities(e.responsibilities());
        job.setRequiredSkills(e.requiredSkills());
        job.setNiceToHaveSkills(e.niceToHaveSkills());
        job.setScreeningQuestions(e.screeningQuestions());
        job.setBiasFlags(e.biasFlags());
        if (job.isAutoPublish()) {
            job.setStatus(JobStatus.PUBLISHED);
            job.setPublishedAt(Instant.now());
        } else {
            job.setStatus(JobStatus.REVIEW);
        }
        log.info("Job {} processed by Job Agent → {}", jobId, job.getStatus());
    }

    /** If the Job Agent crashes, hand the job back to the recruiter instead of leaving it stuck. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markAgentFailed(Long jobId) {
        jobs.findById(jobId).filter(j -> j.getStatus() == JobStatus.PROCESSING).ifPresent(j -> j.setStatus(JobStatus.REVIEW));
    }

    @Transactional
    public JobResponse publish(Long jobId, Long recruiterId) {
        Job job = findOwned(jobId, recruiterId);
        if (job.getStatus() == JobStatus.PROCESSING) throw ApiException.conflict("Job Agent is still processing this job");
        job.setStatus(JobStatus.PUBLISHED);
        job.setPublishedAt(Instant.now());
        return JobResponse.from(job);
    }

    @Transactional
    public JobResponse close(Long jobId, Long recruiterId) {
        Job job = findOwned(jobId, recruiterId);
        job.setStatus(JobStatus.CLOSED);
        return JobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public Page<JobResponse> listPublished(Pageable pageable) {
        return jobs.findByStatusOrderByPublishedAtDesc(JobStatus.PUBLISHED, pageable).map(JobResponse::from);
    }

    @Transactional(readOnly = true)
    public JobResponse getPublished(Long jobId) {
        Job job = find(jobId);
        if (job.getStatus() != JobStatus.PUBLISHED) throw ApiException.notFound("Job", jobId);
        return JobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public JobResponse getOwned(Long jobId, Long recruiterId) {
        return JobResponse.from(findOwned(jobId, recruiterId));
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listMine(Long recruiterId) {
        return jobs.findByRecruiterIdOrderByCreatedAtDesc(recruiterId).stream().map(JobResponse::from).toList();
    }

    public Job find(Long jobId) {
        return jobs.findById(jobId).orElseThrow(() -> ApiException.notFound("Job", jobId));
    }

    public Job findOwned(Long jobId, Long recruiterId) {
        Job job = find(jobId);
        if (!job.getRecruiter().getId().equals(recruiterId)) throw ApiException.forbidden("Not your job");
        return job;
    }
}
