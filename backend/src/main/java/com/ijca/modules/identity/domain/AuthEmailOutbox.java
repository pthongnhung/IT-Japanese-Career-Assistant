package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Hàng đợi thư xác minh / đặt lại mật khẩu song ngữ Việt - Nhật.
 */
@Entity
@Table(name = "auth_email_outbox")
public class AuthEmailOutbox {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "recipient_email", nullable = false, updatable = false, length = 254)
    private String recipientEmail;

    @Column(name = "locale", nullable = false, updatable = false, length = 5)
    private String locale;

    @Column(name = "template_type", nullable = false, updatable = false, length = 40)
    private String templateType;

    @Column(name = "subject", nullable = false, updatable = false, length = 200)
    private String subject;

    @Column(name = "body_text", nullable = false, updatable = false, columnDefinition = "text")
    private String bodyText;

    @Column(name = "dev_token_preview", updatable = false, columnDefinition = "text")
    private String devTokenPreview;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected AuthEmailOutbox() {
    }

    public AuthEmailOutbox(
            UUID id,
            UUID userId,
            String recipientEmail,
            String locale,
            String templateType,
            String subject,
            String bodyText,
            String devTokenPreview,
            String status,
            Instant createdAt,
            Instant sentAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = userId;
        this.recipientEmail = Objects.requireNonNull(recipientEmail, "recipientEmail must not be null");
        this.locale = Objects.requireNonNull(locale, "locale must not be null");
        this.templateType = Objects.requireNonNull(templateType, "templateType must not be null");
        this.subject = Objects.requireNonNull(subject, "subject must not be null");
        this.bodyText = Objects.requireNonNull(bodyText, "bodyText must not be null");
        this.devTokenPreview = devTokenPreview;
        this.status = status != null ? status : "SENT_LOCAL";
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.sentAt = sentAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getLocale() {
        return locale;
    }

    public String getTemplateType() {
        return templateType;
    }

    public String getSubject() {
        return subject;
    }

    public String getBodyText() {
        return bodyText;
    }

    public String getDevTokenPreview() {
        return devTokenPreview;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
