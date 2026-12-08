package com.hireai.controller;

import com.hireai.dto.ApplicationDtos.*;
import com.hireai.security.CurrentUser;
import com.hireai.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 👨‍🎓 Candidate Applies, and the recruiter's view of each application. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;

    // ---------------- Candidate ----------------

    @PostMapping(value = "/jobs/{jobId}/applications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasRole('CANDIDATE')")
    public CandidateApplicationView apply(@PathVariable Long jobId,
                                          @RequestPart("resume") MultipartFile resume,
                                          @RequestParam(value = "coverLetter", required = false) String coverLetter) {
        return applicationService.apply(jobId, CurrentUser.id(), resume, coverLetter);
    }

    @GetMapping("/applications/mine")
    @PreAuthorize("hasRole('CANDIDATE')")
    public List<CandidateApplicationView> mine() {
        return applicationService.listForCandidate(CurrentUser.id());
    }

    // ---------------- Recruiter ----------------

    @GetMapping("/jobs/{jobId}/applications")
    @PreAuthorize("hasRole('RECRUITER')")
    public List<RankedCandidate> ranked(@PathVariable Long jobId) {
        return applicationService.rankedForJob(jobId, CurrentUser.id());
    }

    @GetMapping("/applications/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationDetail detail(@PathVariable Long id) {
        return applicationService.detail(id, CurrentUser.id());
    }

    @GetMapping("/applications/{id}/resume")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Resource> resume(@PathVariable Long id) {
        return Downloads.attachment(applicationService.resumeFile(id, CurrentUser.id()));
    }

    @PostMapping("/applications/{id}/shortlist")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationDetail shortlist(@PathVariable Long id) {
        return applicationService.shortlist(id, CurrentUser.id());
    }

    @PostMapping("/applications/{id}/reject")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationDetail reject(@PathVariable Long id) {
        return applicationService.reject(id, CurrentUser.id());
    }

    @PostMapping("/applications/{id}/hire")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationDetail hire(@PathVariable Long id) {
        return applicationService.hire(id, CurrentUser.id());
    }

    @PostMapping("/applications/{id}/reprocess")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationDetail reprocess(@PathVariable Long id) {
        return applicationService.reprocess(id, CurrentUser.id());
    }
}
