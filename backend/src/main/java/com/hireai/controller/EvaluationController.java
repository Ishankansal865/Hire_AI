package com.hireai.controller;

import com.hireai.dto.EvaluationDtos.EvaluationDetail;
import com.hireai.dto.EvaluationDtos.EvaluationSummary;
import com.hireai.security.CurrentUser;
import com.hireai.service.EvaluationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 🧪 Interview Evaluation reports. */
@RestController
@RequestMapping("/api/evaluations")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @GetMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public List<EvaluationSummary> list() {
        return evaluationService.listForRecruiter(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public EvaluationDetail get(@PathVariable Long id) {
        return evaluationService.detail(id, CurrentUser.id());
    }
}
