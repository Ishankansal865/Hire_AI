package com.hireai.controller;

import com.hireai.dto.CandidateDtos.CandidateProfile;
import com.hireai.dto.CandidateDtos.CandidateSummary;
import com.hireai.security.CurrentUser;
import com.hireai.service.CandidateService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/candidates")
@RequiredArgsConstructor
public class CandidateController {

    private final CandidateService candidateService;

    /** Everyone who applied to the recruiter's jobs. */
    @GetMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public List<CandidateSummary> list() {
        return candidateService.listForRecruiter(CurrentUser.id());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public CandidateProfile me() {
        return candidateService.myProfile(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public CandidateProfile get(@PathVariable Long id) {
        return candidateService.profileForRecruiter(id, CurrentUser.id());
    }
}
