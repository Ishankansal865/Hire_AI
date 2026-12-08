package com.hireai.service;

import com.hireai.agent.EvaluationAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.InterviewEvaluation;
import com.hireai.agent.model.InterviewEvaluation.QuestionFeedback;
import com.hireai.agent.model.TranscriptEntry;
import com.hireai.dto.EvaluationDtos.*;
import com.hireai.dto.InterviewDtos.QuestionView;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.EvaluationRepository;
import com.hireai.repository.InterviewRepository;
import com.hireai.repository.RecommendationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 🧪 Evaluation Agent → Interview Report */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final InterviewRepository interviews;
    private final EvaluationRepository evaluations;
    private final RecommendationRepository recommendations;
    private final EvaluationAgent evaluationAgent;
    private final ApplicationEventPublisher events;

    /** Pipeline step: transcript → Evaluation Agent → Evaluation + per-answer scores. */
    @Transactional
    public void evaluate(Long interviewId) {
        Interview interview = interviews.findById(interviewId).orElseThrow(() -> ApiException.notFound("Interview", interviewId));
        Application app = interview.getApplication();
        List<TranscriptEntry> transcript = interview.getQuestions().stream().map(TranscriptEntry::of).toList();
        InterviewEvaluation e = evaluationAgent.evaluate(interviewId, app.getJob(), transcript);

        Evaluation ev = evaluations.findByInterviewId(interviewId).orElseGet(Evaluation::new);
        ev.setInterview(interview);
        ev.setApplication(app);
        ev.setOverallScore(e.overallScore());
        ev.setTechnicalScore(e.technicalScore());
        ev.setCommunicationScore(e.communicationScore());
        ev.setProblemSolvingScore(e.problemSolvingScore());
        ev.setCultureFitScore(e.cultureFitScore());
        ev.setSummary(e.summary());
        ev.setStrengths(e.strengths());
        ev.setWeaknesses(e.weaknesses());
        evaluations.save(ev);

        // Per-question feedback is stored on each InterviewAnswer
        Map<Integer, QuestionFeedback> feedback = e.questionFeedback().stream()
                .filter(f -> f.sequence() != null)
                .collect(Collectors.toMap(QuestionFeedback::sequence, Function.identity(), (a, b) -> a));
        for (InterviewQuestion q : interview.getQuestions()) {
            QuestionFeedback f = feedback.get(q.getSequence());
            if (f != null && q.getAnswer() != null) {
                q.getAnswer().setScore(f.score() == null ? null : Math.max(0, Math.min(10, f.score())));
                q.getAnswer().setFeedback(f.feedback());
            }
        }

        if (app.getStatus() != ApplicationStatus.HIRED && app.getStatus() != ApplicationStatus.REJECTED) {
            app.setStatus(ApplicationStatus.EVALUATED);
        }
        log.info("Interview {} evaluated: overall={}", interviewId, e.overallScore());
        events.publishEvent(new PipelineEvents.InterviewEvaluated(app.getId()));
    }

    @Transactional(readOnly = true)
    public List<EvaluationSummary> listForRecruiter(Long recruiterId) {
        List<Evaluation> list = evaluations.findForRecruiter(recruiterId);
        List<Long> appIds = list.stream().map(e -> e.getApplication().getId()).toList();
        Map<Long, Recommendation> recs = appIds.isEmpty() ? Map.of() : recommendations.findByApplicationIdIn(appIds).stream()
                .collect(Collectors.toMap(r -> r.getApplication().getId(), Function.identity()));
        return list.stream().map(e -> {
            Application a = e.getApplication();
            Recommendation r = recs.get(a.getId());
            return new EvaluationSummary(e.getId(), e.getInterview().getId(), a.getId(), a.getCandidate().getUser().getFullName(),
                    a.getJob().getId(), a.getJob().getTitle(), e.getOverallScore(), e.getTechnicalScore(),
                    e.getCommunicationScore(), e.getProblemSolvingScore(), e.getCultureFitScore(), a.getMatchScore(),
                    r == null ? null : r.getDecision(), r == null ? null : r.getCompositeScore(), a.getStatus(), e.getCreatedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public EvaluationDetail detail(Long evaluationId, Long recruiterId) {
        Evaluation e = evaluations.findById(evaluationId).orElseThrow(() -> ApiException.notFound("Evaluation", evaluationId));
        Application a = e.getApplication();
        if (!Objects.equals(a.getJob().getRecruiter().getId(), recruiterId)) throw ApiException.forbidden("Not your job");
        return new EvaluationDetail(a.getId(), a.getCandidate().getId(), a.getCandidate().getUser().getFullName(),
                a.getJob().getId(), a.getJob().getTitle(), a.getStatus(), a.getMatchScore(), EvaluationView.from(e),
                e.getInterview().getQuestions().stream().map(QuestionView::from).toList(),
                RecommendationView.from(recommendations.findByApplicationId(a.getId()).orElse(null)));
    }
}
