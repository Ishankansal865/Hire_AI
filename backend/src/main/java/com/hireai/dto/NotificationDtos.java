package com.hireai.dto;

import com.hireai.entity.Notification;
import com.hireai.entity.enums.EmailStatus;

import java.time.Instant;
import java.util.List;

public final class NotificationDtos {

    private NotificationDtos() {}

    public record NotificationView(Long id, String type, String title, String message, String link,
                                   boolean read, EmailStatus emailStatus, Instant createdAt) {
        public static NotificationView from(Notification n) {
            return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(),
                    n.getReadAt() != null, n.getEmailStatus(), n.getCreatedAt());
        }
    }

    /** @param emailEnabled whether an SMTP server is configured, so users know if e-mails go out */
    public record NotificationPage(long unread, boolean emailEnabled, List<NotificationView> items) {}
}
