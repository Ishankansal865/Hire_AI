package com.hireai.service;

import com.hireai.agent.InterviewAgent;
import com.hireai.agent.event.PipelineEvents;
import com.hireai.agent.model.NextQuestion;
import com.hireai.agent.model.ResumeProfile;
import com.hireai.agent.model.TranscriptEntry;
import com.hireai.config.HireAiProperties;
import com.hireai.dto.InterviewDtos.*;
import com.hireai.entity.*;
import com.hireai.entity.enums.ApplicationStatus;
import com.hireai.entity.enums.InterviewStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.ApplicationRepository;
import com.hireai.repository.EvaluationRepository;
import com.hireai.repository.InterviewRepository;
import com.hireai.repository.MatchResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 🎤 Interview Agent → Real-time AI Interview. Shared by the REST API and the WebSocket. */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewRepository interviews;
    private final ApplicationRepository applications;
    private final MatchResultRepository matches;
    private final EvaluationRepository evaluations;
    private final InterviewAgent interviewAgent;
    private final ApplicationEventPublisher events;
    private final HireAiProperties properties;
    private final SettingsService settings;

    /** Pipeline step: schedule an interview once a candidate is shortlisted (idempotent). */
    @Transactional
    public void scheduleFor(Long applicationId) {
        if (interviews.findByApplicationId(applicationId).isPresent()) return;
        Application app = applications.findById(applicationId)
                .orElseThrow(() -> ApiException.notFound("Application", applicationId));
        Interview i = new Interview();
        i.setApplication(app);
        i.setMaxQuestions(settings.interviewMaxQuestions());
        interviews.save(i);
        log.info("Interview {} scheduled for application {}", i.getId(), applicationId);
    }

    @Transactional
    public InterviewState start(Long interviewId, Long userId) {
        Interview i = findForCandidate(interviewId, userId);
        switch (i.getStatus()) {
            case COMPLETED, CANCELLED -> throw ApiException.conflict("Interview already " + i.getStatus());
            case IN_PROGRESS -> { return state(i); } // reconnect: resume where they left off
            case SCHEDULED -> {
                i.setStatus(InterviewStatus.IN_PROGRESS);
                i.setStartedAt(Instant.now());
                i.getApplication().setStatus(ApplicationStatus.INTERVIEWING);
                askNext(i);
                return state(i);
            }
        }
        throw new IllegalStateException();
    }

    @Transactional
    public InterviewState answer(Long interviewId, Long userId, String content, AnswerSignals signals) {
        Interview i = findForCandidate(interviewId, userId);
        if (i.getStatus() != InterviewStatus.IN_PROGRESS) throw ApiException.conflict("Interview is not in progress");
        InterviewQuestion open = i.openQuestion();
        if (open == null) throw ApiException.conflict("No open question");

        InterviewAnswer a = new InterviewAnswer();
        a.setQuestion(open);
        a.setContent(content.trim());
        a.setAnsweredAt(Instant.now());
        recordSignals(a, signals);
        open.setAnswer(a);

        if (i.answeredCount() >= i.getMaxQuestions()) {
            complete(i);
        } else {
            askNext(i);
        }
        return state(i);
    }

    /** Candidate ends early; remaining questions are not asked. */
    @Transactional
    public InterviewState finish(Long interviewId, Long userId) {
        Interview i = findForCandidate(interviewId, userId);
        if (i.getStatus() == InterviewStatus.IN_PROGRESS) complete(i);
        return state(i);
    }

    @Transactional(readOnly = true)
    public InterviewState currentState(Long interviewId, Long userId) {
        return state(findForCandidate(interviewId, userId));
    }

    @Transactional(readOnly = true)
    public List<InterviewSummary> listForCandidate(Long userId) {
        return summaries(interviews.findForCandidateUser(userId));
    }

    @Transactional(readOnly = true)
    public List<InterviewSummary> listForRecruiter(Long recruiterId) {
        return summaries(interviews.findForRecruiter(recruiterId));
    }

    @Transactional(readOnly = true)
    public Transcript transcriptForRecruiter(Long interviewId, Long recruiterId) {
        Interview i = find(interviewId);
        if (!i.getApplication().getJob().getRecruiter().getId().equals(recruiterId)) throw ApiException.forbidden("Not your job");
        return new Transcript(i.getId(), i.getStatus(), i.getApplication().getCandidate().getUser().getFullName(),
                i.getApplication().getJob().getTitle(), i.getQuestions().stream().map(QuestionView::from).toList());
    }

    // ------------------------------------------------------------------

    private List<InterviewSummary> summaries(List<Interview> list) {
        List<Long> appIds = list.stream().map(i -> i.getApplication().getId()).toList();
        Map<Long, Evaluation> evals = appIds.isEmpty() ? Map.of() : evaluations.findByApplicationIdIn(appIds).stream()
                .collect(Collectors.toMap(e -> e.getApplication().getId(), Function.identity()));
        return list.stream().map(i -> {
            Application a = i.getApplication();
            Evaluation e = evals.get(a.getId());
            return new InterviewSummary(i.getId(), a.getId(), a.getCandidate().getId(), a.getCandidate().getUser().getFullName(),
                    a.getJob().getId(), a.getJob().getTitle(), i.getStatus(), (int) i.answeredCount(), i.getMaxQuestions(),
                    i.getStartedAt(), i.getEndedAt(), e == null ? null : e.getId(), e == null ? null : e.getOverallScore());
        }).toList();
    }

    /** Values come from the browser, so keep them within sensible limits. */
    private static void recordSignals(InterviewAnswer a, AnswerSignals s) {
        if (s == null) return;
        a.setPasteCount(clamp(s.pasteCount(), 1000));
        a.setPastedChars(clamp(s.pastedChars(), 1_000_000));
        a.setLeaveCount(clamp(s.leaveCount(), 1000));
        a.setAwaySeconds(clamp(s.awaySeconds(), 7 * 24 * 3600));
        a.setVoiceUsed(s.voiceUsed());
    }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(max, v)); }

    private void askNext(Interview i) {
        Application app = i.getApplication();
        int n = i.getQuestions().size() + 1;
        List<String> missing = matches.findByApplicationId(app.getId()).map(MatchResult::getMissingSkills).orElse(List.of());
        List<TranscriptEntry> history = i.getQuestions().stream().map(TranscriptEntry::of).toList();
        NextQuestion q = interviewAgent.nextQuestion(i.getId(), app.getJob(), ResumeProfile.of(app.getResume()),
                history, n, i.getMaxQuestions(), missing);
        if (q.question() == null || q.question().isBlank()) throw new IllegalStateException("Interview Agent returned no question");

        InterviewQuestion question = new InterviewQuestion();
        question.setInterview(i);
        question.setSequence(n);
        question.setText(q.question().trim());
        String category = q.category() == null ? "GENERAL" : q.category().trim().toUpperCase();
        question.setCategory(category.length() > 20 ? category.substring(0, 20) : category);
        question.setAskedAt(Instant.now());
        i.getQuestions().add(question);
    }

    private void complete(Interview i) {
        i.getQuestions().removeIf(q -> !q.isAnswered()); // drop an unanswered trailing question
        i.setStatus(InterviewStatus.COMPLETED);
        i.setEndedAt(Instant.now());
        i.getApplication().setStatus(ApplicationStatus.INTERVIEWED);
        events.publishEvent(new PipelineEvents.InterviewCompleted(i.getId()));
        log.info("Interview {} completed with {} answers", i.getId(), i.answeredCount());
    }

    private InterviewState state(Interview i) {
        InterviewQuestion open = i.getStatus() == InterviewStatus.IN_PROGRESS ? i.openQuestion() : null;
        return new InterviewState(i.getId(), i.getStatus(),
                open == null ? (int) i.answeredCount() : open.getSequence(), i.getMaxQuestions(),
                open == null ? null : open.getCategory(),
                open == null ? null : open.getText(),
                i.getStatus() == InterviewStatus.COMPLETED);
    }

    private Interview find(Long id) {
        return interviews.findById(id).orElseThrow(() -> ApiException.notFound("Interview", id));
    }

    private Interview findForCandidate(Long id, Long userId) {
        Interview i = find(id);
        if (!i.getApplication().getCandidate().getUser().getId().equals(userId)) throw ApiException.forbidden("Not your interview");
        return i;
    }
}
