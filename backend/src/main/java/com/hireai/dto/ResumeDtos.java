package com.hireai.dto;

import com.hireai.agent.model.ResumeProfile;
import com.hireai.dto.MatchingDtos.MatchView;
import com.hireai.entity.Resume;

import java.time.Instant;
import java.util.List;

public final class ResumeDtos {

    private ResumeDtos() {}

    /** Resume Agent analysis of one resume. */
    public record ResumeView(Long resumeId, String fileName, String candidateName, String email, String phone,
                             String currentTitle, Double totalExperienceYears, String summary, List<String> skills,
                             List<String> education, List<String> experience, List<String> certifications,
                             List<String> strengths, List<String> redFlags, Instant analyzedAt) {

        public static ResumeView from(Resume r) {
            if (r == null || !r.isAnalyzed()) return null;
            return new ResumeView(r.getId(), r.getOriginalFileName(), r.getParsedName(), r.getEmail(), r.getPhone(),
                    r.getCurrentTitle(), r.getTotalExperienceYears(), r.getSummary(), r.getSkills(), r.getEducation(),
                    r.getExperience(), r.getCertifications(), r.getStrengths(), r.getRedFlags(), r.getAnalyzedAt());
        }

        public static ResumeView from(ResumeProfile p, String fileName) {
            return new ResumeView(null, fileName, p.candidateName(), p.email(), p.phone(), p.currentTitle(),
                    p.totalExperienceYears(), p.summary(), p.skills(), p.education(), p.experience(),
                    p.certifications(), p.strengths(), p.redFlags(), Instant.now());
        }
    }

    /** One row of the Resume Analyzer list. */
    public record ResumeSummary(Long resumeId, Long applicationId, Long candidateId, String candidateName,
                                Long jobId, String jobTitle, String fileName, String currentTitle,
                                Double totalExperienceYears, List<String> skills, int strengthsCount,
                                int redFlagsCount, Double matchScore, Instant analyzedAt) {}

    /** Result of the standalone Resume Analyzer tool (nothing is saved). */
    public record AnalyzerResult(ResumeView resume, Long jobId, String jobTitle, MatchView match, int wordCount) {}
}
