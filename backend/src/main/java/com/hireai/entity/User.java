package com.hireai.entity;

import com.hireai.entity.enums.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A login account: recruiter, candidate or admin. Candidates also get a {@link Candidate} profile. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    private String company;
    private String phone;

    /** False when an administrator has disabled the account. Null (older rows) counts as enabled. */
    @Column(columnDefinition = "boolean default true")
    private Boolean enabled = true;

    private Instant lastLoginAt;

    public boolean isActive() {
        return enabled == null || enabled;
    }
}
