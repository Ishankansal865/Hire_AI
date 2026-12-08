package com.hireai.controller;

import com.hireai.dto.NotificationDtos.NotificationPage;
import com.hireai.security.CurrentUser;
import com.hireai.service.notify.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 🔔 The signed-in user's notifications (bell icon). */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public NotificationPage list(@RequestParam(defaultValue = "30") int limit) {
        return notificationService.list(CurrentUser.id(), limit);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable Long id) {
        notificationService.markRead(id, CurrentUser.id());
    }

    @PostMapping("/read-all")
    public Map<String, Integer> readAll() {
        return Map.of("updated", notificationService.markAllRead(CurrentUser.id()));
    }
}
