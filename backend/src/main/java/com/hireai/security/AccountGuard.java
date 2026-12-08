package com.hireai.security;

import com.hireai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Turns a JWT into the current user, checking the database so that a disabled account or a changed
 * role takes effect immediately, not only when the token expires.
 */
@Component
@RequiredArgsConstructor
public class AccountGuard {

    private final JwtService jwtService;
    private final UserRepository users;

    public Optional<AuthUser> resolve(String token) {
        return jwtService.parse(token)
                .flatMap(t -> users.findById(t.id()))
                .filter(u -> u.isActive())
                .map(u -> new AuthUser(u.getId(), u.getEmail(), u.getRole()));
    }
}
