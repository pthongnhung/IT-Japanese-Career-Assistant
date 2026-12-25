package com.ijca.modules.career.domain;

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
 * Phiên bản hồ sơ bất biến (Immutable Append-Only Versioning).
 * Mọi cột nội dung (user_id, rev, target_id, parent_id, snapshot, created_at) đều updatable = false
 * và được bảo vệ bổ sung bởi trigger PostgreSQL trg_profile_version_immutable;
 * chỉ cờ is_current được phép đổi sang false khi chốt phiên bản mới hơn.
 */
@Entity
@Table(name = "profile_version")
public class ProfileVersion {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "rev", nullable = false, updatable = false)
    private int rev;

    @Column(name = "target_id", updatable = false)
    private UUID targetId;

    @Column(name = "parent_id", updatable = false)
    private UUID parentId;

    @Column(name = "is_current", nullable = false)
    private boolean current;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String snapshot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProfileVersion() {
        // Yêu cầu của JPA
    }

    public ProfileVersion(
            UUID id,
            UUID userId,
            int rev,
            UUID targetId,
            UUID parentId,
            boolean current,
            String snapshot,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.rev = rev;
        this.targetId = targetId;
        this.parentId = parentId;
        this.current = current;
        this.snapshot = snapshot != null ? snapshot : "{}";
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public void markNotCurrent() {
        this.current = false;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getRev() {
        return rev;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public UUID getParentId() {
        return parentId;
    }

    public boolean isCurrent() {
        return current;
    }

    public String getSnapshot() {
        return snapshot;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String toEtag() {
        return "\"v" + rev + "\"";
    }
}
