package com.hireai.controller;

import com.hireai.dto.InterviewDtos.*;
import com.hireai.security.CurrentUser;
import com.hireai.service.InterviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 🎤 AI Interview over REST. For real-time use, prefer the WebSocket at /ws/interview;
 * both share {@link InterviewService}.
 */
@RestController
@RequestMapping("/api/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @GetMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public List<InterviewSummary> forRecruiter() {
        return interviewService.listForRecruiter(CurrentUser.id());
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CANDIDATE')")
    public List<InterviewSummary> mine() {
        return interviewService.listForCandidate(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public InterviewState state(@PathVariable Long id) {
        return interviewService.currentState(id, CurrentUser.id());
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('CANDIDATE')")
    public InterviewState start(@PathVariable Long id) {
        return interviewService.start(id, CurrentUser.id());
    }

    @PostMapping("/{id}/answers")
    @PreAuthorize("hasRole('CANDIDATE')")
    public InterviewState answer(@PathVariable Long id, @Valid @RequestBody AnswerRequest request) {
        return interviewService.answer(id, CurrentUser.id(), request.answer(), request.signals());
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize("hasRole('CANDIDATE')")
    public InterviewState finish(@PathVariable Long id) {
        return interviewService.finish(id, CurrentUser.id());
    }

    @GetMapping("/{id}/transcript")
    @PreAuthorize("hasRole('RECRUITER')")
    public Transcript transcript(@PathVariable Long id) {
        return interviewService.transcriptForRecruiter(id, CurrentUser.id());
    }
}
