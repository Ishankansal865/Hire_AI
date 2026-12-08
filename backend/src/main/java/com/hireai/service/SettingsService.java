package com.hireai.service;

import com.hireai.config.HireAiProperties;
import com.hireai.dto.AdminDtos.PlatformSettings;
import com.hireai.entity.AppSetting;
import com.hireai.exception.ApiException;
import com.hireai.repository.AppSettingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ⚙️ Platform settings an administrator can change at run time (no restart needed).
 * Values are stored in the app_settings table and kept in memory; unset keys fall back to application.yml.
 */
@Slf4j
@Service
public class SettingsService {

    public static final String CANDIDATE_SIGNUP = "registration.candidates.enabled";
    public static final String RECRUITER_SIGNUP = "registration.recruiters.enabled";
    public static final String SHORTLIST_THRESHOLD = "pipeline.default-shortlist-threshold";
    public static final String INTERVIEW_QUESTIONS = "interview.max-questions";
    public static final String AI_ENABLED = "ai.enabled";
    public static final String EMAIL_ENABLED = "email.enabled";

    private final AppSettingRepository repository;
    private final Map<String, String> defaults = new LinkedHashMap<>();
    private final Map<String, String> cache = new ConcurrentHashMap<>();
    private volatile boolean loaded;

    public SettingsService(AppSettingRepository repository, HireAiProperties properties) {
        this.repository = repository;
        defaults.put(CANDIDATE_SIGNUP, "true");
        defaults.put(RECRUITER_SIGNUP, "true");
        defaults.put(SHORTLIST_THRESHOLD, String.valueOf(properties.pipeline().defaultShortlistThreshold()));
        defaults.put(INTERVIEW_QUESTIONS, String.valueOf(properties.pipeline().interviewMaxQuestions()));
        defaults.put(AI_ENABLED, "true");
        defaults.put(EMAIL_ENABLED, "true");
    }

    // ---------------- typed getters used across the app ----------------

    public boolean candidateSignupOpen() { return bool(CANDIDATE_SIGNUP); }
    public boolean recruiterSignupOpen() { return bool(RECRUITER_SIGNUP); }
    public int defaultShortlistThreshold() { return integer(SHORTLIST_THRESHOLD); }
    public int interviewMaxQuestions() { return integer(INTERVIEW_QUESTIONS); }
    public boolean aiEnabled() { return bool(AI_ENABLED); }
    public boolean emailEnabled() { return bool(EMAIL_ENABLED); }

    public PlatformSettings current() {
        return new PlatformSettings(candidateSignupOpen(), recruiterSignupOpen(), defaultShortlistThreshold(),
                interviewMaxQuestions(), aiEnabled(), emailEnabled());
    }

    // ---------------- update ----------------

    @Transactional
    public PlatformSettings update(PlatformSettings s, String adminEmail) {
        if (s.defaultShortlistThreshold() < 0 || s.defaultShortlistThreshold() > 100) throw ApiException.badRequest("Shortlist threshold must be between 0 and 100");
        if (s.interviewMaxQuestions() < 3 || s.interviewMaxQuestions() > 12) throw ApiException.badRequest("AI interview length must be between 3 and 12 questions");
        save(CANDIDATE_SIGNUP, s.candidateSignupOpen(), adminEmail);
        save(RECRUITER_SIGNUP, s.recruiterSignupOpen(), adminEmail);
        save(SHORTLIST_THRESHOLD, s.defaultShortlistThreshold(), adminEmail);
        save(INTERVIEW_QUESTIONS, s.interviewMaxQuestions(), adminEmail);
        save(AI_ENABLED, s.aiEnabled(), adminEmail);
        save(EMAIL_ENABLED, s.emailEnabled(), adminEmail);
        log.info("Platform settings changed by {}: {}", adminEmail, s);
        return current();
    }

    // ---------------- helpers ----------------

    private void save(String key, Object value, String adminEmail) {
        AppSetting row = repository.findById(key).orElseGet(AppSetting::new);
        row.setKey(key);
        row.setValue(String.valueOf(value));
        row.setUpdatedAt(Instant.now());
        row.setUpdatedBy(adminEmail);
        repository.save(row);
        cache.put(key, row.getValue());
    }

    private String raw(String key) {
        if (!loaded) {
            try {
                repository.findAll().forEach(r -> cache.put(r.getKey(), r.getValue()));
                loaded = true;
            } catch (Exception e) {
                log.warn("Could not load settings, using defaults: {}", e.getMessage());
            }
        }
        return cache.getOrDefault(key, defaults.get(key));
    }

    private boolean bool(String key) { return Boolean.parseBoolean(raw(key)); }

    private int integer(String key) {
        try {
            return Integer.parseInt(raw(key));
        } catch (NumberFormatException e) {
            return Integer.parseInt(defaults.get(key));
        }
    }
}
