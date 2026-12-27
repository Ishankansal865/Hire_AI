package com.hireai.dto;

import com.hireai.entity.InterviewAnswer;
import com.hireai.entity.InterviewQuestion;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 🔎 How one interview answer was given: pasted text, time away from the page and time taken.
 * These are hints for the recruiter to follow up on, never proof of cheating. They are not passed
 * to any agent, so they cannot change a score or a recommendation.
 *
 * @param recorded false when the browser sent no activity (e.g. interviews taken before this feature)
 * @param signals  what is worth a closer look, in plain words; empty when nothing stands out
 */
public record IntegrityView(boolean recorded, Long answerSeconds, int pasteCount, int pastedChars,
                            int leaveCount, int awaySeconds, boolean voiceUsed, List<String> signals) {

    /** Shorter pastes are usually a name, a link or a corrected phrase. */
    static final int MIN_PASTED_CHARS = 40;
    /** Shorter absences are usually an accidental click. */
    static final int MIN_AWAY_SECONDS = 5;
    /** Sustained typing speed that few people reach while also composing an answer. */
    static final int MAX_TYPING_WPM = 100;
    static final int MIN_WORDS_FOR_SPEED = 40;

    public static IntegrityView from(InterviewQuestion q) {
        InterviewAnswer a = q.getAnswer();
        if (a == null) return null;
        Long seconds = q.getAskedAt() == null || a.getAnsweredAt() == null ? null
                : Math.max(0, Duration.between(q.getAskedAt(), a.getAnsweredAt()).toSeconds());
        if (a.getPasteCount() == null) return new IntegrityView(false, seconds, 0, 0, 0, 0, false, List.of());

        int pastes = or0(a.getPasteCount()), pasted = or0(a.getPastedChars());
        int leaves = or0(a.getLeaveCount()), away = or0(a.getAwaySeconds());
        boolean voice = Boolean.TRUE.equals(a.getVoiceUsed());

        List<String> signals = new ArrayList<>();
        boolean pastedText = pasted >= MIN_PASTED_CHARS;
        if (pastedText) {
            signals.add("Pasted %d characters (the answer is %d characters long)".formatted(pasted, a.getContent().length()));
        }
        if (leaves > 0 && away >= MIN_AWAY_SECONDS) {
            signals.add("Left the page %s, %d seconds in total".formatted(leaves == 1 ? "once" : leaves + " times", away));
        }
        // A paste already explains a fast answer, and speaking is naturally faster than typing.
        int words = a.getContent().isBlank() ? 0 : a.getContent().trim().split("\\s+").length;
        if (!pastedText && !voice && seconds != null && words >= MIN_WORDS_FOR_SPEED
                && words * 60.0 / Math.max(1, seconds) > MAX_TYPING_WPM) {
            signals.add("Typed %d words in %d seconds, faster than most people type".formatted(words, seconds));
        }
        return new IntegrityView(true, seconds, pastes, pasted, leaves, away, voice, signals);
    }

    private static int or0(Integer v) { return v == null ? 0 : v; }
}
