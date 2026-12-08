package com.hireai.service.notify;

import com.hireai.dto.NotificationDtos.NotificationPage;
import com.hireai.dto.NotificationDtos.NotificationView;
import com.hireai.entity.Notification;
import com.hireai.entity.User;
import com.hireai.entity.enums.EmailStatus;
import com.hireai.exception.ApiException;
import com.hireai.repository.NotificationRepository;
import com.hireai.service.notify.EmailService.Email;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** In-app notifications (bell icon) plus their e-mail copies. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final EmailService emailService;

    /**
     * Stores an in-app notification for {@code user} and, when {@code email} is given, sends the
     * e-mail copy. Call from a transaction (the pipeline listeners run in their own).
     */
    @Transactional
    public Notification notify(User user, String type, String title, String message, String link, Email email) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(truncate(title, 200));
        n.setMessage(message);
        n.setLink(link);
        notifications.save(n);
        n.setEmailStatus(email == null ? EmailStatus.NONE : emailService.send(user.getEmail(), user.getFullName(), email));
        return n;
    }

    @Transactional(readOnly = true)
    public NotificationPage list(Long userId, int limit) {
        var items = notifications.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, Math.max(1, Math.min(limit, 100))))
                .stream().map(NotificationView::from).toList();
        return new NotificationPage(notifications.countByUserIdAndReadAtIsNull(userId), emailService.isConfigured(), items);
    }

    @Transactional
    public void markRead(Long id, Long userId) {
        Notification n = notifications.findById(id).orElseThrow(() -> ApiException.notFound("Notification", id));
        if (!n.getUser().getId().equals(userId)) throw ApiException.forbidden("Not your notification");
        if (n.getReadAt() == null) n.setReadAt(Instant.now());
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notifications.markAllRead(userId, Instant.now());
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
