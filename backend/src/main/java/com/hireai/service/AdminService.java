package com.hireai.service;

import com.hireai.dto.AdminDtos.*;
import com.hireai.entity.Candidate;
import com.hireai.entity.User;
import com.hireai.entity.enums.AgentRunStatus;
import com.hireai.entity.enums.Role;
import com.hireai.exception.ApiException;
import com.hireai.llm.LlmClient;
import com.hireai.repository.*;
import com.hireai.service.notify.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.*;

/** 🛡️ Administrator tools: manage accounts, platform settings and system health. */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository users;
    private final CandidateRepository candidates;
    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final InterviewRepository interviews;
    private final ScheduledInterviewRepository schedules;
    private final AgentRunRepository agentRuns;
    private final SettingsService settings;
    private final PasswordEncoder encoder;
    private final LlmClient llm;
    private final EmailService email;
    private final Environment env;

    // ---------------- overview ----------------

    @Transactional(readOnly = true)
    public AdminOverview overview() {
        Map<Role, Long> byRole = new EnumMap<>(Role.class);
        long disabled = 0;
        for (Role r : Role.values()) {
            long all = users.countByRole(r);
            byRole.put(r, all);
            disabled += all - users.countByRoleAndEnabledTrue(r);
        }
        var health = agentRuns.aggregateStats().stream()
                .map(a -> new AgentHealth(a.getAgent(), a.getTotalRuns(), a.getFallbackRuns(), a.getFailedRuns(), a.getAvgDurationMs()))
                .toList();
        var recent = agentRuns.findTop25ByOrderByCreatedAtDesc().stream().map(RecentRun::from).toList();
        return new AdminOverview(byRole, disabled, jobs.count(), applications.count(), interviews.count(), schedules.count(),
                agentRuns.count(), agentRuns.countByStatus(AgentRunStatus.FAILED), health, recent, systemInfo());
    }

    public SystemInfo systemInfo() {
        String url = env.getProperty("spring.datasource.url", "");
        String db = url.startsWith("jdbc:postgresql") ? "PostgreSQL" : url.startsWith("jdbc:h2") ? "H2 (built-in)" : url;
        return new SystemInfo("1.0.0", db, llm.isConfigured(), llm.modelName(), email.isConfigured(),
                System.getProperty("java.version"), Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()));
    }

    // ---------------- users ----------------

    @Transactional(readOnly = true)
    public List<AdminUserView> listUsers() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    @Transactional
    public AdminUserView createUser(CreateUserRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) throw ApiException.conflict("A user with this e-mail already exists");
        User u = new User();
        u.setEmail(req.email().trim().toLowerCase(Locale.ROOT));
        u.setPasswordHash(encoder.encode(req.password()));
        u.setFullName(req.fullName().trim());
        u.setRole(req.role());
        u.setCompany(blankToNull(req.company()));
        u.setPhone(blankToNull(req.phone()));
        u.setEnabled(true);
        users.save(u);
        if (u.getRole() == Role.CANDIDATE) {
            Candidate c = new Candidate();
            c.setUser(u);
            c.setPhone(u.getPhone());
            candidates.save(c);
        }
        return view(u);
    }

    @Transactional
    public AdminUserView updateUser(Long id, UpdateUserRequest req, Long adminId) {
        User u = find(id);
        boolean self = u.getId().equals(adminId);
        if (self && !req.enabled()) throw ApiException.conflict("You cannot disable your own account");
        if (self && req.role() != Role.ADMIN) throw ApiException.conflict("You cannot remove your own administrator role");

        if (req.role() != u.getRole()) {
            if (u.getRole() == Role.CANDIDATE || req.role() == Role.CANDIDATE) {
                throw ApiException.conflict("Candidates have their own profile and applications, so they cannot change role. Create a new account instead.");
            }
            if (u.getRole() == Role.RECRUITER && jobs.countByRecruiterId(u.getId()) > 0) {
                throw ApiException.conflict("This recruiter has posted jobs, so the role cannot be changed");
            }
        }
        boolean losesAdmin = u.getRole() == Role.ADMIN && u.isActive() && (req.role() != Role.ADMIN || !req.enabled());
        if (losesAdmin && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw ApiException.conflict("At least one active administrator must remain");
        }
        u.setFullName(req.fullName().trim());
        u.setRole(req.role());
        u.setCompany(blankToNull(req.company()));
        u.setPhone(blankToNull(req.phone()));
        u.setEnabled(req.enabled());
        return view(u);
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest req) {
        find(id).setPasswordHash(encoder.encode(req.password()));
    }

    // ---------------- settings ----------------

    public SettingsPage settingsPage() {
        return new SettingsPage(settings.current(), systemInfo());
    }

    public SettingsPage updateSettings(PlatformSettings s, String adminEmail) {
        settings.update(s, adminEmail);
        return settingsPage();
    }

    // ---------------- helpers ----------------

    private AdminUserView view(User u) {
        long activity = switch (u.getRole()) {
            case RECRUITER -> jobs.countByRecruiterId(u.getId());
            case CANDIDATE -> applications.countByCandidateUserId(u.getId());
            case ADMIN -> 0;
        };
        return AdminUserView.from(u, activity);
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User", id));
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
