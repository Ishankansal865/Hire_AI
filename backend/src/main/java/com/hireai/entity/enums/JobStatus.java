package com.hireai.entity.enums;

public enum JobStatus {
    /** Saved, waiting for the Job Agent. */
    PROCESSING,
    /** Job Agent finished; recruiter must approve (autoPublish = false). */
    REVIEW,
    PUBLISHED,
    CLOSED
}
