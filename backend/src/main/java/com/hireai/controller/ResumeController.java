package com.hireai.controller;

import com.hireai.dto.ResumeDtos.AnalyzerResult;
import com.hireai.dto.ResumeDtos.ResumeSummary;
import com.hireai.dto.ResumeDtos.ResumeView;
import com.hireai.security.CurrentUser;
import com.hireai.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 📄 Resume Analyzer. */
@RestController
@RequestMapping("/api/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    /** Resumes the Resume Agent has analysed for the recruiter's jobs (optionally one job). */
    @GetMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public List<ResumeSummary> list(@RequestParam(required = false) Long jobId) {
        return resumeService.listForRecruiter(CurrentUser.id(), jobId);
    }

    @GetMapping("/{id}")
    public ResumeView get(@PathVariable Long id) {
        return resumeService.view(id, CurrentUser.get());
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> file(@PathVariable Long id) {
        return Downloads.attachment(resumeService.file(id, CurrentUser.get()));
    }

    /** Try the Resume Agent (and Matching Agent, if jobId is given) on any resume. Nothing is saved. */
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalyzerResult analyze(@RequestPart("resume") MultipartFile resume,
                                  @RequestParam(value = "jobId", required = false) Long jobId) {
        return resumeService.analyzeUpload(resume, jobId, CurrentUser.get());
    }
}
