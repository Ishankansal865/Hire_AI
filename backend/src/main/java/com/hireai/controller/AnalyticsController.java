package com.hireai.controller;

import com.hireai.dto.AnalyticsDtos.Dashboard;
import com.hireai.security.CurrentUser;
import com.hireai.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 📊 Recruiter Dashboard and Analytics. insights=true asks the Analytics Agent for written insights. */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('RECRUITER')")
    public Dashboard dashboard(@RequestParam(defaultValue = "false") boolean insights) {
        return analyticsService.dashboard(CurrentUser.id(), insights);
    }
}
