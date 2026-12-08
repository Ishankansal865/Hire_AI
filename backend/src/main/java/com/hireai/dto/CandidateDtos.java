package com.hireai.dto;

import com.hireai.dto.ApplicationDtos.RankedCandidate;
import com.hireai.entity.enums.ApplicationStatus;

import java.time.Instant;
import java.util.List;

public final class CandidateDtos {

    private CandidateDtos() {}

    /** One row of the recruiter's Candidates list. */
    public record CandidateSummary(Long candidateId, String name, String email, String phone, String headline,
                                   Double totalExperienceYears, List<String> skills, int applications,
                                   Double bestMatchScore, Long latestApplicationId, String latestJobTitle,
                                   ApplicationStatus latestStatus, Instant lastAppliedAt) {}

    /** A candidate's profile plus their applications (to the recruiter's jobs, or all of them for the candidate). */
    public record CandidateProfile(Long candidateId, String name, String email, String phone, String headline,
                                   Double totalExperienceYears, String summary, List<String> skills,
                                   List<RankedCandidate> applications) {}
}
