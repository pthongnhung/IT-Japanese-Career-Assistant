package com.ijca.modules.opportunities.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Phiên bản JD lưu nguyên văn nội dung ứng viên dán (không tự động trim hay chỉnh sửa originalText).
 * approvedAt luôn NULL ở T007 (danh sách yêu cầu ở trạng thái nháp đến khi T008 cho phép duyệt).
 */
@Entity
@Table(name = "jd_version")
public class JdVersion {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "root_id", nullable = false, updatable = false)
    private UUID rootId;

    @Column(name = "parent_id", updatable = false)
    private UUID parentId;

    @Column(name = "rev", nullable = false, updatable = false)
    private int rev;

    @Column(name = "original_text", nullable = false, updatable = false, columnDefinition = "text")
    private String originalText;

    @Column(name = "source_url", updatable = false, length = 500)
    private String sourceUrl;

    @Column(name = "task_lang", nullable = false, updatable = false, length = 5)
    private String taskLang;

    @Column(name = "feedback_lang", nullable = false, updatable = false, length = 5)
    private String feedbackLang;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JdVersion() {
        // Yêu cầu của JPA
    }

    public JdVersion(
            UUID id,
            UUID userId,
            UUID rootId,
            int rev,
            String originalText,
            String sourceUrl,
            String taskLang,
            String feedbackLang,
            Instant approvedAt,
            Instant createdAt
    ) {
        this(id, userId, rootId, null, rev, originalText, sourceUrl, taskLang, feedbackLang, approvedAt, createdAt);
    }

    public JdVersion(
            UUID id,
            UUID userId,
            UUID rootId,
            UUID parentId,
            int rev,
            String originalText,
            String sourceUrl,
            String taskLang,
            String feedbackLang,
            Instant approvedAt,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.rootId = rootId != null ? rootId : this.id;
        this.parentId = parentId;
        this.rev = rev;
        // Giữ nguyên văn từng ký tự, xuống dòng, khoảng trắng và Unicode
        this.originalText = Objects.requireNonNull(originalText, "originalText must not be null");
        this.sourceUrl = sourceUrl;
        this.taskLang = Objects.requireNonNull(taskLang, "taskLang must not be null");
        this.feedbackLang = Objects.requireNonNull(feedbackLang, "feedbackLang must not be null");
        this.approvedAt = approvedAt;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getRootId() {
        return rootId;
    }

    public UUID getParentId() {
        return parentId;
    }

    public int getRev() {
        return rev;
    }

    public String getOriginalText() {
        return originalText;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getTaskLang() {
        return taskLang;
    }

    public String getFeedbackLang() {
        return feedbackLang;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
