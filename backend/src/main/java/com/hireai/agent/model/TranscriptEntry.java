package com.hireai.agent.model;

import com.hireai.entity.InterviewQuestion;

/** One question/answer pair, as the Interview and Evaluation agents see it. */
public record TranscriptEntry(int sequence, String category, String question, String answer) {

    public static TranscriptEntry of(InterviewQuestion q) {
        return new TranscriptEntry(q.getSequence(), q.getCategory(), q.getText(),
                q.getAnswer() == null ? null : q.getAnswer().getContent());
    }
}
