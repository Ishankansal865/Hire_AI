package com.hireai.controller;

import com.hireai.dto.JobDtos.CreateJobRequest;
import com.hireai.dto.JobDtos.JobResponse;
import com.hireai.dto.JobDtos.PageResponse;
import com.hireai.security.CurrentUser;
import com.hireai.service.JobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Jobs: public job board for candidates, management for recruiters. */
@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    @GetMapping("/public")
    public PageResponse<JobResponse> listPublished(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "12") int size) {
        return PageResponse.of(jobService.listPublished(PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100))));
    }

    @GetMapping("/public/{id}")
    public JobResponse getPublished(@PathVariable Long id) {
        return jobService.getPublished(id);
    }

    /** 👨‍💼 Recruiter → Create Job. Returns 202: the Job Agent runs in the background. */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasRole('RECRUITER')")
    public JobResponse create(@Valid @RequestBody CreateJobRequest request) {
        return jobService.create(CurrentUser.id(), request);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('RECRUITER')")
    public List<JobResponse> mine() {
        return jobService.listMine(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public JobResponse get(@PathVariable Long id) {
        return jobService.getOwned(id, CurrentUser.id());
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasRole('RECRUITER')")
    public JobResponse publish(@PathVariable Long id) {
        return jobService.publish(id, CurrentUser.id());
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('RECRUITER')")
    public JobResponse close(@PathVariable Long id) {
        return jobService.close(id, CurrentUser.id());
    }
}
