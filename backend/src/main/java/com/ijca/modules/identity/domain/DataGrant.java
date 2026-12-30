package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Bản ghi quyền sử dụng dữ liệu cho AI (FR-DATA-001, API-008, AUX-003, AUX-030).
 * Chỉ có bản ghi quyết định GRANT mới cho phép gửi dữ liệu; mặc định đóng hoàn toàn (BR-006, BR-018).
 */
@Entity
@Table(name = "data_grant")
public class DataGrant {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sources", nullable = false, columnDefinition = "jsonb")
    private String sourcesJson;

    @Column(name = "purpose", nullable = false, length = 120)
    private String purpose;

    @Column(name = "provider", nullable = false, length = 120)
    private String provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 16)
    private DataGrantDecision decision;

    @Column(name = "policy_version", nullable = false, length = 64)
    private String policyVersion;

    @Column(name = "revision", nullable = false)
    private int revision;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DataGrant() {
    }

    public DataGrant(
            UUID id,
            UUID userId,
            String sourcesJson,
            String purpose,
            String provider,
            DataGrantDecision decision,
            String policyVersion,
            int revision,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.sourcesJson = Objects.requireNonNull(sourcesJson, "sourcesJson must not be null");
        this.purpose = Objects.requireNonNull(purpose, "purpose must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.decision = Objects.requireNonNull(decision, "decision must not be null");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion must not be null");
        this.revision = revision;
        Instant now = createdAt != null ? createdAt : Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateGrant(
            String sourcesJson,
            String purpose,
            String provider,
            DataGrantDecision decision,
            String policyVersion,
            Instant now
    ) {
        this.sourcesJson = Objects.requireNonNull(sourcesJson, "sourcesJson must not be null");
        this.purpose = Objects.requireNonNull(purpose, "purpose must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.decision = Objects.requireNonNull(decision, "decision must not be null");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion must not be null");
        this.revision = this.revision + 1;
        this.updatedAt = now;
    }

    public void revokeImmediately(Instant now) {
        this.decision = DataGrantDecision.REVOKE;
        this.revision = this.revision + 1;
        this.updatedAt = now;
    }

    public boolean isGranted() {
        return this.decision == DataGrantDecision.GRANT;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getSourcesJson() {
        return sourcesJson;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getProvider() {
        return provider;
    }

    public DataGrantDecision getDecision() {
        return decision;
    }

    public String getPolicyVersion() {
        return policyVersion;
    }

    public int getRevision() {
        return revision;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
