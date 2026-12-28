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
 * Bản ghi bất biến truy vết quyết định duyệt từng dòng (CONFIRMED / EDITED / REMOVED / ADDED)
 * gắn với phiên bản mới (jdVersionId), phiên bản gốc (baseVersionId) và ID dòng nguồn (sourceRequirementId).
 */
@Entity
@Table(name = "jd_requirement_decision")
public class JdRequirementDecision {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "jd_version_id", nullable = false, updatable = false)
    private UUID jdVersionId;

    @Column(name = "base_version_id", nullable = false, updatable = false)
    private UUID baseVersionId;

    @Column(name = "seq", nullable = false, updatable = false)
    private int seq;

    @Column(name = "source_requirement_id", updatable = false)
    private UUID sourceRequirementId;

    @Column(name = "target_requirement_id", updatable = false)
    private UUID targetRequirementId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, updatable = false, length = 20)
    private JdRequirementDecisionType decision;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JdRequirementDecision() {
        // Yêu cầu của JPA
    }

    public JdRequirementDecision(
            UUID id,
            UUID userId,
            UUID jdVersionId,
            UUID baseVersionId,
            int seq,
            UUID sourceRequirementId,
            UUID targetRequirementId,
            JdRequirementDecisionType decision,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.jdVersionId = Objects.requireNonNull(jdVersionId, "jdVersionId must not be null");
        this.baseVersionId = Objects.requireNonNull(baseVersionId, "baseVersionId must not be null");
        this.seq = seq;
        this.sourceRequirementId = sourceRequirementId;
        this.targetRequirementId = targetRequirementId;
        this.decision = Objects.requireNonNull(decision, "decision must not be null");
        this.createdAt = createdAt != null ? createdAt : Instant.now();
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

    public UUID getBaseVersionId() {
        return baseVersionId;
    }

    public int getSeq() {
        return seq;
    }

    public UUID getSourceRequirementId() {
        return sourceRequirementId;
    }

    public UUID getTargetRequirementId() {
        return targetRequirementId;
    }

    public JdRequirementDecisionType getDecision() {
        return decision;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
