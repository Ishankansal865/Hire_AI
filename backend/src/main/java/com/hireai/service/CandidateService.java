package com.hireai.service;

import com.hireai.dto.ApplicationDtos.RankedCandidate;
import com.hireai.dto.CandidateDtos.CandidateProfile;
import com.hireai.dto.CandidateDtos.CandidateSummary;
import com.hireai.entity.Application;
import com.hireai.entity.Candidate;
import com.hireai.entity.User;
import com.hireai.entity.enums.Role;
import com.hireai.exception.ApiException;
import com.hireai.repository.ApplicationRepository;
import com.hireai.repository.CandidateRepository;
import com.hireai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Candidate profiles: created at sign-up, kept current by the Resume Agent. */
@Service
public class CandidateService {

    private final CandidateRepository candidates;
    private final UserRepository users;
    private final ApplicationRepository applications;
    private final ApplicationService applicationService;

    public CandidateService(CandidateRepository candidates, UserRepository users, ApplicationRepository applications,
                            @Lazy ApplicationService applicationService) {
        this.candidates = candidates;
        this.users = users;
        this.applications = applications;
        this.applicationService = applicationService;
    }

    /** The candidate profile for a CANDIDATE user, created on first use if missing. */
    @Transactional
    public Candidate forUser(Long userId) {
        return candidates.findByUserId(userId).orElseGet(() -> {
            User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId));
            if (u.getRole() != Role.CANDIDATE) throw ApiException.forbidden("Only candidates have a candidate profile");
            Candidate c = new Candidate();
            c.setUser(u);
            c.setPhone(u.getPhone());
            return candidates.save(c);
        });
    }

    @Transactional(readOnly = true)
    public Candidate forUserReadOnly(Long userId) {
        return candidates.findByUserId(userId).orElse(null);
    }

    /** Everyone who applied to the recruiter's jobs, most recent activity first. */
    @Transactional(readOnly = true)
    public List<CandidateSummary> listForRecruiter(Long recruiterId) {
        Map<Long, List<Application>> byCandidate = applications.findAllForRecruiter(recruiterId).stream()
                .collect(Collectors.groupingBy(a -> a.getCandidate().getId(), LinkedHashMap::new, Collectors.toList()));
        List<CandidateSummary> out = new ArrayList<>();
        byCandidate.forEach((candidateId, apps) -> {
            Candidate c = apps.get(0).getCandidate();
            Application latest = apps.get(0); // ordered by createdAt desc
            Double best = apps.stream().map(Application::getMatchScore).filter(Objects::nonNull).max(Double::compare).orElse(null);
            out.add(new CandidateSummary(c.getId(), c.getUser().getFullName(), c.getUser().getEmail(), c.getPhone(),
                    c.getHeadline(), c.getTotalExperienceYears(), c.getSkills().stream().limit(8).toList(), apps.size(),
                    best, latest.getId(), latest.getJob().getTitle(), latest.getStatus(), latest.getCreatedAt()));
        });
        return out;
    }

    @Transactional(readOnly = true)
    public CandidateProfile profileForRecruiter(Long candidateId, Long recruiterId) {
        Candidate c = candidates.findById(candidateId).orElseThrow(() -> ApiException.notFound("Candidate", candidateId));
        List<Application> apps = applications.findByCandidateForRecruiter(candidateId, recruiterId);
        if (apps.isEmpty()) throw ApiException.forbidden("This candidate has not applied to your jobs");
        return profile(c, applicationService.toRanked(apps));
    }

    @Transactional
    public CandidateProfile myProfile(Long userId) {
        Candidate c = forUser(userId);
        return profile(c, applicationService.toRanked(applications.findByCandidateIdOrderByCreatedAtDesc(c.getId())));
    }

    private CandidateProfile profile(Candidate c, List<RankedCandidate> apps) {
        User u = c.getUser();
        return new CandidateProfile(c.getId(), u.getFullName(), u.getEmail(), c.getPhone(), c.getHeadline(),
                c.getTotalExperienceYears(), c.getSummary(), c.getSkills(), apps);
    }
}
