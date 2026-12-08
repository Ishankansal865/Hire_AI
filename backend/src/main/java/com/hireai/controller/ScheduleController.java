package com.hireai.controller;

import com.hireai.dto.ScheduleDtos.*;
import com.hireai.security.CurrentUser;
import com.hireai.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 📅 Interview scheduling: recruiters book human rounds, candidates see their schedule. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    // ---------------- Recruiter ----------------

    @PostMapping("/applications/{applicationId}/schedule")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RECRUITER')")
    public ScheduleView schedule(@PathVariable Long applicationId, @Valid @RequestBody ScheduleRequest request) {
        return scheduleService.schedule(applicationId, CurrentUser.id(), request);
    }

    @GetMapping("/applications/{applicationId}/schedule")
    @PreAuthorize("hasRole('RECRUITER')")
    public List<ScheduleView> forApplication(@PathVariable Long applicationId) {
        return scheduleService.forApplication(applicationId, CurrentUser.id());
    }

    @GetMapping("/schedule")
    @PreAuthorize("hasRole('RECRUITER')")
    public List<ScheduleView> forRecruiter() {
        return scheduleService.forRecruiter(CurrentUser.id());
    }

    @PutMapping("/schedule/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ScheduleView reschedule(@PathVariable Long id, @Valid @RequestBody ScheduleRequest request) {
        return scheduleService.reschedule(id, CurrentUser.id(), request);
    }

    @PostMapping("/schedule/{id}/cancel")
    @PreAuthorize("hasRole('RECRUITER')")
    public ScheduleView cancel(@PathVariable Long id, @Valid @RequestBody(required = false) CancelRequest request) {
        return scheduleService.cancel(id, CurrentUser.id(), request);
    }

    @PostMapping("/schedule/{id}/complete")
    @PreAuthorize("hasRole('RECRUITER')")
    public ScheduleView complete(@PathVariable Long id, @Valid @RequestBody(required = false) CompleteRequest request) {
        return scheduleService.complete(id, CurrentUser.id(), request);
    }

    // ---------------- Candidate ----------------

    @GetMapping("/schedule/mine")
    @PreAuthorize("hasRole('CANDIDATE')")
    public List<ScheduleView> mine() {
        return scheduleService.forCandidate(CurrentUser.id());
    }

    // ---------------- Both ----------------

    @GetMapping("/schedule/{id}/calendar.ics")
    public ResponseEntity<String> calendar(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("hireai-interview-" + id + ".ics").build().toString())
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .body(scheduleService.calendarFile(id, CurrentUser.id()));
    }
}
