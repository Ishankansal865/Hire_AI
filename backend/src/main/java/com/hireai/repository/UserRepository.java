package com.hireai.repository;

import com.hireai.entity.User;
import com.hireai.entity.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByRole(Role role);
    long countByRoleAndEnabledTrue(Role role);
    List<User> findAllByOrderByCreatedAtDesc();
}
