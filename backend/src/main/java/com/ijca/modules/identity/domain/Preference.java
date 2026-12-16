package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Tùy chọn ngôn ngữ song ngữ (VI/JA) và múi giờ IANA theo chủ sở hữu (quan hệ 1-1 với account).
 */
@Entity
@Table(name = "preference")
public class Preference {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private UUID userId;

    @Column(name = "ui_lang", nullable = false, length = 5)
    private String uiLang;

    @Column(name = "task_lang", nullable = false, length = 5)
    private String taskLang;

    @Column(name = "feedback_lang", nullable = false, length = 5)
    private String feedbackLang;

    @Column(name = "zone", nullable = false, length = 64)
    private String zone;

    @Column(name = "rev", nullable = false)
    private int rev;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Preference() {
        // Yêu cầu của JPA
    }

    public Preference(
            UUID id,
            UUID userId,
            String uiLang,
            String taskLang,
            String feedbackLang,
            String zone,
            int rev,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.uiLang = Objects.requireNonNull(uiLang, "uiLang must not be null");
        this.taskLang = Objects.requireNonNull(taskLang, "taskLang must not be null");
        this.feedbackLang = Objects.requireNonNull(feedbackLang, "feedbackLang must not be null");
        this.zone = Objects.requireNonNull(zone, "zone must not be null");
        this.rev = rev;
        Instant now = createdAt != null ? createdAt : Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getUiLang() {
        return uiLang;
    }

    public String getTaskLang() {
        return taskLang;
    }

    public String getFeedbackLang() {
        return feedbackLang;
    }

    public String getZone() {
        return zone;
    }

    public int getRev() {
        return rev;
    }

    public String toEtag() {
        return "\"v" + rev + "\"";
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
