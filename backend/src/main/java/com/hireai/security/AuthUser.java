package com.hireai.security;

import com.hireai.entity.enums.Role;

/** Lightweight principal stored in the SecurityContext. */
public record AuthUser(Long id, String email, Role role) {}
