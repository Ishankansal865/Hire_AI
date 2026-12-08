package com.hireai.entity.enums;

/** Human interview rounds a recruiter can schedule after the AI interview. */
public enum InterviewRound {
    TECHNICAL("Technical round"),
    HR("HR round"),
    MANAGERIAL("Managerial round"),
    FINAL("Final round");

    private final String label;

    InterviewRound(String label) { this.label = label; }

    public String label() { return label; }
}
