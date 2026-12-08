package com.hireai.entity.enums;

/** What happened to the e-mail copy of a notification. */
public enum EmailStatus {
    SENT,            // delivered to the SMTP server
    FAILED,          // SMTP server refused it or was unreachable
    NOT_CONFIGURED,  // no SMTP server configured: only the in-app notification exists
    NONE             // this notification has no e-mail copy
}
