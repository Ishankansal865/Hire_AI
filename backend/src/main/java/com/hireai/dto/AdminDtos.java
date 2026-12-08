package com.hireai.dto;

import com.hireai.entity.AgentRun;
import com.hireai.entity.User;
import com.hireai.entity.enums.AgentName;
import com.hireai.entity.enums.AgentRunStatus;
import com.hireai.entity.enums.Role;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class AdminDtos {

    private AdminDtos() {}

    // ---------------- users ----------------

    /** @param activity jobs posted (recruiter) or applications made (candidate) */
    public record AdminUserView(Long id, String email, String fullName, Role role, String company, String phone,
                                boolean enabled, long activity, Instant lastLoginAt, Instant createdAt) {
        public static AdminUserView from(User u, long activity) {
            return new AdminUserView(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getCompany(), u.getPhone(),
                    u.isActive(), activity, u.getLastLoginAt(), u.getCreatedAt());
        }
    }

    public record CreateUserRequest(@NotBlank @Email String email,
                                    @NotBlank @Size(min = 8, max = 100) String password,
                                    @NotBlank @Size(max = 120) String fullName,
                                    @NotNull Role role,
                                    @Size(max = 120) String company,
                                    @Size(max = 40) String phone) {}

    public record UpdateUserRequest(@NotBlank @Size(max = 120) String fullName,
                                    @NotNull Role role,
                                    @Size(max = 120) String company,
                                    @Size(max = 40) String phone,
                                    @NotNull Boolean enabled) {}

    public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 100) String password) {}

    // ---------------- settings ----------------

    public record PlatformSettings(boolean candidateSignupOpen, boolean recruiterSignupOpen,
                                   int defaultShortlistThreshold, int interviewMaxQuestions,
                                   boolean aiEnabled, boolean emailEnabled) {}

    /** Read-only facts about the running system, shown next to the settings. */
    public record SystemInfo(String version, String database, boolean llmConfigured, String llmModel,
                             boolean smtpConfigured, String javaVersion, Instant startedAt) {}

    public record SettingsPage(PlatformSettings settings, SystemInfo system) {}

    // ---------------- overview ----------------

    public record AgentHealth(AgentName agent, long runs, long fallbackRuns, long failedRuns, Double avgMs) {}

    public record RecentRun(Long id, AgentName agent, AgentRunStatus status, boolean usedLlm, Long durationMs,
                            String subjectType, Long subjectId, String errorMessage, Instant at) {
        public static RecentRun from(AgentRun r) {
            return new RecentRun(r.getId(), r.getAgent(), r.getStatus(), r.isUsedLlm(), r.getDurationMs(),
                    r.getSubjectType(), r.getSubjectId(), r.getErrorMessage(), r.getCreatedAt());
        }
    }

    public record AdminOverview(Map<Role, Long> usersByRole, long disabledUsers, long jobs, long applications,
                                long interviews, long scheduledRounds, long agentRuns, long failedAgentRuns,
                                List<AgentHealth> agents, List<RecentRun> recentRuns, SystemInfo system) {}
}
