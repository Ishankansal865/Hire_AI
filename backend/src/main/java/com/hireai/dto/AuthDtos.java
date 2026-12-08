package com.hireai.dto;

import com.hireai.entity.User;
import com.hireai.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank String fullName,
            @NotNull Role role,
            String company,
            String phone) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record UserResponse(Long id, String email, String fullName, Role role, String company, Long candidateId) {
        public static UserResponse from(User u, Long candidateId) {
            return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.getCompany(), candidateId);
        }
    }

    public record AuthResponse(String token, UserResponse user) {}
}
