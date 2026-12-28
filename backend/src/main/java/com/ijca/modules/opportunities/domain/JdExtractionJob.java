package com.ijca.modules.opportunities.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Bản ghi trạng thái tác vụ trích xuất JD cho T007 theo hợp đồng OpenAPI components.schemas.Job (API-015).
 */
@Entity
@Table(name = "jd_extraction_job")
public class JdExtractionJob {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "jd_version_id", nullable = false, updatable = false)
    private UUID jdVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 20)
    private JdJobState state;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "retry_after")
    private Integer retryAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected JdExtractionJob() {
        // Yêu cầu của JPA
    }

    public JdExtractionJob(
            UUID id,
            UUID userId,
            UUID jdVersionId,
            JdJobState state,
            String errorCode,
            Integer retryAfter,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.jdVersionId = Objects.requireNonNull(jdVersionId, "jdVersionId must not be null");
        this.state = Objects.requireNonNull(state, "state must not be null");
        this.errorCode = errorCode;
        this.retryAfter = retryAfter;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.updatedAt = updatedAt != null ? updatedAt : this.createdAt;
    }

    public void markSucceeded(Instant now) {
        this.state = JdJobState.SUCCEEDED;
        this.errorCode = null;
        this.retryAfter = null;
        this.updatedAt = now != null ? now : Instant.now();
    }

    public void markFailed(String errorCode, Instant now) {
        this.state = JdJobState.FAILED;
        this.errorCode = errorCode;
        this.retryAfter = null;
        this.updatedAt = now != null ? now : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getJdVersionId() {
        return jdVersionId;
    }

    public JdJobState getState() {
        return state;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Integer getRetryAfter() {
        return retryAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
