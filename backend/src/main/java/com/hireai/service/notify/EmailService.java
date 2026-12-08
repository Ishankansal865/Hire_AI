package com.hireai.service.notify;

import com.hireai.config.HireAiProperties;
import com.hireai.entity.enums.EmailStatus;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

/**
 * Sends HireAI e-mails. Works only when an SMTP server is configured (spring.mail.host); otherwise
 * every call returns {@link EmailStatus#NOT_CONFIGURED} and the in-app notification is the only copy.
 */
@Slf4j
@Service
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final HireAiProperties properties;
    private final com.hireai.service.SettingsService settings;

    public EmailService(ObjectProvider<JavaMailSender> mailSender, HireAiProperties properties,
                        com.hireai.service.SettingsService settings) {
        this.mailSender = mailSender;
        this.properties = properties;
        this.settings = settings;
    }

    /** An e-mail: subject, paragraphs of text, an optional button and an optional calendar invite. */
    public record Email(String subject, String body, String actionLabel, String actionPath, String calendarInvite) {
        public static Email of(String subject, String body, String actionLabel, String actionPath) {
            return new Email(subject, body, actionLabel, actionPath, null);
        }
    }

    /** An SMTP server is configured. */
    public boolean isConfigured() {
        return mailSender.getIfAvailable() != null;
    }

    /** E-mails actually go out: SMTP configured and not switched off by an administrator. */
    public boolean isActive() {
        return isConfigured() && settings.emailEnabled();
    }

    public EmailStatus send(String to, String recipientName, Email email) {
        if (!settings.emailEnabled()) {
            log.info("E-mail not sent (switched off in Admin settings) to {}: {}", to, email.subject());
            return EmailStatus.DISABLED;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.info("E-mail not sent (no SMTP server configured) to {}: {}", to, email.subject());
            return EmailStatus.NOT_CONFIGURED;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.mail().from());
            helper.setTo(to);
            helper.setSubject(email.subject());
            String url = email.actionPath() == null ? null : appUrl() + email.actionPath();
            helper.setText(plainText(recipientName, email, url), html(recipientName, email, url));
            if (email.calendarInvite() != null) {
                helper.addAttachment("interview.ics",
                        new ByteArrayResource(email.calendarInvite().getBytes(StandardCharsets.UTF_8)), "text/calendar; charset=UTF-8");
            }
            sender.send(message);
            log.info("E-mail sent to {}: {}", to, email.subject());
            return EmailStatus.SENT;
        } catch (Exception e) {
            log.warn("E-mail to {} failed: {}", to, e.getMessage());
            return EmailStatus.FAILED;
        }
    }

    private String appUrl() {
        String url = properties.mail().appUrl();
        return url == null ? "" : url.replaceAll("/+$", "");
    }

    private static String plainText(String name, Email email, String url) {
        StringBuilder sb = new StringBuilder("Hi ").append(firstName(name)).append(",\n\n").append(email.body()).append("\n\n");
        if (url != null) sb.append(email.actionLabel()).append(": ").append(url).append("\n\n");
        return sb.append("— HireAI\nThis is an automated message from the HireAI recruitment platform.").toString();
    }

    private static String html(String name, Email email, String url) {
        StringBuilder paragraphs = new StringBuilder();
        for (String para : email.body().split("\n\n")) {
            paragraphs.append("<p style=\"margin:0 0 14px;line-height:1.55\">")
                    .append(HtmlUtils.htmlEscape(para).replace("\n", "<br>")).append("</p>");
        }
        String button = url == null ? "" : """
                <p style="margin:22px 0 6px"><a href="%s" style="background:#2563eb;color:#ffffff;text-decoration:none;\
                padding:11px 20px;border-radius:9px;font-weight:600;display:inline-block">%s</a></p>"""
                .formatted(HtmlUtils.htmlEscape(url), HtmlUtils.htmlEscape(email.actionLabel()));
        return """
                <div style="background:#f5f6fb;padding:28px 12px;font-family:Segoe UI,Arial,sans-serif;color:#0f172a">
                  <div style="max-width:560px;margin:0 auto;background:#ffffff;border-radius:14px;overflow:hidden;border:1px solid #e2e8f0">
                    <div style="background:#0f172a;color:#ffffff;padding:16px 24px;font-weight:700;font-size:18px">
                      <span style="background:#2563eb;border-radius:7px;padding:2px 8px;margin-right:8px">H</span>HireAI
                    </div>
                    <div style="padding:24px">
                      <h2 style="margin:0 0 14px;font-size:19px">%s</h2>
                      <p style="margin:0 0 14px">Hi %s,</p>
                      %s
                      %s
                    </div>
                    <div style="padding:14px 24px;background:#f8fafc;color:#64748b;font-size:12px">
                      Automated message from the HireAI recruitment platform.
                    </div>
                  </div>
                </div>""".formatted(HtmlUtils.htmlEscape(email.subject()), HtmlUtils.htmlEscape(firstName(name)), paragraphs, button);
    }

    private static String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "there";
        return fullName.trim().split("\\s+")[0];
    }
}
