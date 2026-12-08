package com.hireai.controller;

import com.hireai.dto.AdminDtos.*;
import com.hireai.security.CurrentUser;
import com.hireai.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 🛡️ Administrator area: users, platform settings and system health. Admins only. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/overview")
    public AdminOverview overview() {
        return adminService.overview();
    }

    @GetMapping("/users")
    public List<AdminUserView> users() {
        return adminService.listUsers();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserView create(@Valid @RequestBody CreateUserRequest request) {
        return adminService.createUser(request);
    }

    @PutMapping("/users/{id}")
    public AdminUserView update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return adminService.updateUser(id, request, CurrentUser.id());
    }

    @PostMapping("/users/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request) {
        adminService.resetPassword(id, request);
    }

    @GetMapping("/settings")
    public SettingsPage settings() {
        return adminService.settingsPage();
    }

    @PutMapping("/settings")
    public SettingsPage updateSettings(@RequestBody PlatformSettings settings) {
        return adminService.updateSettings(settings, CurrentUser.get().email());
    }
}
