package com.ijca.modules.documents.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Phiên bản CV bất biến (T010, FR-CV-003, BR-008, BR-016).
 * Lưu giữ chính xác profile_version_id, jd_version_id (nếu có), template_id, parent_id (khi sao chép),
 * task_lang và toàn bộ ảnh chụp nội dung đã xác nhận (content JSONB).
 */
@Entity
@Table(name = "cv_version")
public class CvVersion {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "cv_id", nullable = false, updatable = false)
    private UUID cvId;

    @Column(name = "rev", nullable = false, updatable = false)
    private int rev;

    @Column(name = "parent_id", updatable = false)
    private UUID parentId;

    @Column(name = "profile_version_id", nullable = false, updatable = false)
    private UUID profileVersionId;

    @Column(name = "jd_version_id", updatable = false)
    private UUID jdVersionId;

    @Column(name = "template_id", nullable = false, updatable = false)
    private UUID templateId;

    @Column(name = "task_lang", nullable = false, updatable = false, length = 5)
    private String taskLang;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String contentJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CvVersion() {
        // Yêu cầu của JPA
    }

    public CvVersion(
            UUID id,
            UUID userId,
            UUID cvId,
            int rev,
            UUID parentId,
            UUID profileVersionId,
            UUID jdVersionId,
            UUID templateId,
            String taskLang,
            String contentJson,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.cvId = Objects.requireNonNull(cvId, "cvId must not be null");
        this.rev = rev;
        this.parentId = parentId;
        this.profileVersionId = Objects.requireNonNull(profileVersionId, "profileVersionId must not be null");
        this.jdVersionId = jdVersionId;
        this.templateId = Objects.requireNonNull(templateId, "templateId must not be null");
        this.taskLang = Objects.requireNonNull(taskLang, "taskLang must not be null");
        this.contentJson = Objects.requireNonNull(contentJson, "contentJson must not be null");
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getCvId() {
        return cvId;
    }

    public int getRev() {
        return rev;
    }

    public UUID getParentId() {
        return parentId;
    }

    public UUID getProfileVersionId() {
        return profileVersionId;
    }

    public UUID getJdVersionId() {
        return jdVersionId;
    }

    public UUID getTemplateId() {
        return templateId;
    }

    public String getTaskLang() {
        return taskLang;
    }

    public String getContentJson() {
        return contentJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
