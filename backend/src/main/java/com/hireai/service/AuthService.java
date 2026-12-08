package com.hireai.service;

import com.hireai.dto.AuthDtos.*;
import com.hireai.entity.Candidate;
import com.hireai.entity.User;
import com.hireai.entity.enums.Role;
import com.hireai.exception.ApiException;
import com.hireai.repository.CandidateRepository;
import com.hireai.repository.UserRepository;
import com.hireai.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final CandidateRepository candidates;
    private final CandidateService candidateService;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN) throw ApiException.forbidden("Cannot self-register as ADMIN");
        if (users.existsByEmailIgnoreCase(req.email())) throw ApiException.conflict("Email already registered");
        User u = new User();
        u.setEmail(req.email().toLowerCase());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setFullName(req.fullName().trim());
        u.setRole(req.role());
        u.setCompany(req.company());
        u.setPhone(req.phone());
        users.save(u);

        Long candidateId = null;
        if (u.getRole() == Role.CANDIDATE) {
            Candidate c = new Candidate();
            c.setUser(u);
            c.setPhone(req.phone());
            candidateId = candidates.save(c).getId();
        }
        return new AuthResponse(jwtService.generate(u), UserResponse.from(u, candidateId));
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(req.email())
                .filter(user -> encoder.matches(req.password(), user.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        return new AuthResponse(jwtService.generate(u), UserResponse.from(u, candidateIdFor(u)));
    }

    @Transactional
    public UserResponse me(Long userId) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId));
        return UserResponse.from(u, candidateIdFor(u));
    }

    private Long candidateIdFor(User u) {
        return u.getRole() == Role.CANDIDATE ? candidateService.forUser(u.getId()).getId() : null;
    }
}
