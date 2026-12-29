package com.ijca.modules.documents.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Thực thể gốc quản lý một CV độc lập của ứng viên (T010, FR-CV-003, BR-008, BR-016).
 * Mỗi CV (gồm cả bản sao theo vị trí ứng tuyển khác) có cvId riêng và chuỗi cv_version độc lập.
 */
@Entity
@Table(name = "cv")
public class Cv {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "current_version_id")
    private UUID currentVersionId;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Cv() {
        // Yêu cầu của JPA
    }

    public Cv(UUID id, UUID userId, String name, Instant now) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.name = Objects.requireNonNull(name, "name must not be null").trim();
        this.createdAt = now != null ? now : Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void attachCurrentVersion(UUID versionId, Instant now) {
        this.currentVersionId = Objects.requireNonNull(versionId, "versionId must not be null");
        this.updatedAt = now != null ? now : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public UUID getCurrentVersionId() {
        return currentVersionId;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
