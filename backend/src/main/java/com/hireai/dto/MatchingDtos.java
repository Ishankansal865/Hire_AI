package com.hireai.dto;

import com.hireai.agent.model.MatchAssessment;
import com.hireai.entity.MatchResult;
import com.hireai.entity.enums.ApplicationStatus;

import java.util.List;

public final class MatchingDtos {

    private MatchingDtos() {}

    public record MatchView(double overallScore, double skillScore, double experienceScore, double semanticScore,
                            List<String> matchedSkills, List<String> missingSkills, String rationale) {
        public static MatchView from(MatchResult m) {
            return m == null ? null : new MatchView(m.getOverallScore(), m.getSkillScore(), m.getExperienceScore(),
                    m.getSemanticScore(), m.getMatchedSkills(), m.getMissingSkills(), m.getRationale());
        }

        public static MatchView from(MatchAssessment m) {
            return new MatchView(m.overallScore(), m.skillScore(), m.experienceScore(), m.semanticScore(),
                    m.matchedSkills(), m.missingSkills(), m.rationale());
        }
    }

    /** One ranked candidate on the AI Matching board. */
    public record MatchRow(Integer rank, Long applicationId, Long candidateId, String candidateName,
                           ApplicationStatus status, boolean aboveThreshold, MatchView match) {}

    /** AI Matching board for one job. */
    public record MatchBoard(Long jobId, String jobTitle, int shortlistThreshold, List<String> requiredSkills,
                             List<String> niceToHaveSkills, int applicants, int pending, List<MatchRow> rows) {}
}
