package com.hireai;

import com.hireai.dto.IntegrityView;
import com.hireai.entity.InterviewAnswer;
import com.hireai.entity.InterviewQuestion;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrityViewTest {

    private static final Instant ASKED = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void ordinaryAnswerHasNoSignals() {
        assertThat(view(60, 90, 0, 0, 0, 0, false).signals()).isEmpty();
    }

    @Test
    void smallPasteAndBriefAbsenceAreIgnored() {
        IntegrityView v = view(60, 90, 1, 20, 1, 2, false);
        assertThat(v.signals()).isEmpty();
        assertThat(v.pasteCount()).isEqualTo(1); // still visible to the recruiter as a plain fact
    }

    @Test
    void pastedTextAndTimeAwayAreReported() {
        IntegrityView v = view(60, 5, 1, 290, 2, 45, false);
        assertThat(v.signals()).hasSize(2); // the paste explains the speed, so speed is not repeated
        assertThat(v.signals().get(0)).startsWith("Pasted 290 characters");
        assertThat(v.signals().get(1)).isEqualTo("Left the page 2 times, 45 seconds in total");
    }

    @Test
    void veryFastTypingIsReportedButFastSpeechIsNot() {
        assertThat(view(60, 20, 0, 0, 0, 0, false).signals()).singleElement().asString().startsWith("Typed 60 words in 20 seconds");
        assertThat(view(60, 20, 0, 0, 0, 0, true).signals()).isEmpty();
    }

    @Test
    void unansweredAndUnrecordedAnswers() {
        assertThat(IntegrityView.from(new InterviewQuestion())).isNull();
        InterviewQuestion q = question(60, 5);
        assertThat(IntegrityView.from(q).recorded()).isFalse();
        assertThat(IntegrityView.from(q).signals()).isEmpty();
        assertThat(IntegrityView.from(q).answerSeconds()).isEqualTo(5);
    }

    private static InterviewQuestion question(int words, int seconds) {
        InterviewQuestion q = new InterviewQuestion();
        q.setAskedAt(ASKED);
        InterviewAnswer a = new InterviewAnswer();
        a.setContent("word ".repeat(words).trim());
        a.setAnsweredAt(ASKED.plusSeconds(seconds));
        q.setAnswer(a);
        return q;
    }

    private static IntegrityView view(int words, int seconds, int pastes, int chars, int leaves, int away, boolean voice) {
        InterviewQuestion q = question(words, seconds);
        InterviewAnswer a = q.getAnswer();
        a.setPasteCount(pastes);
        a.setPastedChars(chars);
        a.setLeaveCount(leaves);
        a.setAwaySeconds(away);
        a.setVoiceUsed(voice);
        return IntegrityView.from(q);
    }
}
