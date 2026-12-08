package com.hireai.entity;

import com.hireai.entity.enums.EmailStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** An in-app notification (bell icon). An e-mail copy is sent when SMTP is configured. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "notifications", indexes = @Index(columnList = "user_id, createdAt"))
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Short machine-readable kind, e.g. SHORTLISTED, INTERVIEW_SCHEDULED. */
    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    /** In-app path to open, e.g. /applications/12. */
    @Column(length = 300)
    private String link;

    private Instant readAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmailStatus emailStatus = EmailStatus.NONE;
}
