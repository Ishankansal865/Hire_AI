package com.hireai.controller;

import com.hireai.dto.MatchingDtos.MatchBoard;
import com.hireai.security.CurrentUser;
import com.hireai.service.MatchingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 🎯 AI Matching: ranked candidates with the full score breakdown. */
@RestController
@RequestMapping("/api/matching")
@RequiredArgsConstructor
public class MatchingController {

    private final MatchingService matchingService;

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public MatchBoard board(@PathVariable Long jobId) {
        return matchingService.board(jobId, CurrentUser.id());
    }
}
