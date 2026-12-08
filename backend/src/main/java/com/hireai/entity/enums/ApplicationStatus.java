package com.hireai.entity.enums;

/** Where an application is in the HireAI pipeline. */
public enum ApplicationStatus {
    SUBMITTED,          // candidate applied
    RESUME_ANALYZED,    // Resume Agent done
    MATCHED,            // Matching Agent scored it, below the shortlist threshold
    SHORTLISTED,        // above threshold or recruiter override -> interview scheduled
    INTERVIEWING,       // real-time AI interview in progress
    INTERVIEWED,        // interview finished, waiting for evaluation
    EVALUATED,          // Evaluation Agent report ready
    RECOMMENDED,        // Recommendation Agent decision ready
    HIRED,
    REJECTED
}
