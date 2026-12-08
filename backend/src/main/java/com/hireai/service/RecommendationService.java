package com.hireai.service;

import com.hireai.agent.RecommendationAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.HiringAdvice;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.entity.Application;
import com.hireai.entity.Recommendation;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.ApplicationRepository;
import com.hireai.repository.EvaluationRepository;
import com.hireai.repository.MatchResultRepository;
import com.hireai.repository.RecommendationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 🧑‍💼 Recommendation Agent → Hiring Recommendation */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final ApplicationRepository applications;
    private final MatchResultRepository matches;
    private final EvaluationRepository evaluations;
    private final RecommendationRepository recommendations;
    private final RecommendationAgent recommendationAgent;
    private final ApplicationEventPublisher events;

    /** Pipeline step: all evidence → Recommendation Agent → Recommendation. */
    @Transactional
    public void recommend(Long applicationId) {
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application", applicationId));
        HiringAdvice advice = recommendationAgent.recommend(applicationId, app.getJob(),
                ResumeProfile.of(app.getResume()),
                matches.findByApplicationId(applicationId).orElse(null),
                evaluations.findByApplicationId(applicationId).orElse(null));

        Recommendation rec = recommendations.findByApplicationId(applicationId).orElseGet(Recommendation::new);
        rec.setApplication(app);
        rec.setDecision(advice.decision());
        rec.setConfidence(advice.confidence());
        rec.setCompositeScore(advice.compositeScore());
        rec.setReasoning(advice.reasoning());
        rec.setRisks(advice.risks());
        rec.setNextSteps(advice.nextSteps());
        recommendations.save(rec);

        // A recruiter may already have decided while the agents were working; don't overwrite that.
        if (app.getStatus() != ApplicationStatus.HIRED && app.getStatus() != ApplicationStatus.REJECTED) {
            app.setStatus(ApplicationStatus.RECOMMENDED);
        }
        events.publishEvent(new PipelineEvents.RecommendationReady(applicationId));
        log.info("Application {} recommendation: {} ({})", applicationId, advice.decision(), advice.compositeScore());
    }
}
