package com.hireai.config;

import com.hireai.entity.User;
import com.hireai.entity.enums.Role;
import com.hireai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Creates the first administrator on start-up when none exists (nobody can sign up as admin). */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final HireAiProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.countByRole(Role.ADMIN) > 0) return;
        var cfg = properties.admin();
        String email = cfg.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            log.warn("No administrator exists and {} is already used by another account; set ADMIN_EMAIL to create one", email);
            return;
        }
        User admin = new User();
        admin.setEmail(email);
        admin.setPasswordHash(encoder.encode(cfg.password()));
        admin.setFullName(cfg.fullName());
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        users.save(admin);
        log.warn("Created the first administrator account {}. Log in and change its password (ADMIN_PASSWORD).", email);
    }
}
