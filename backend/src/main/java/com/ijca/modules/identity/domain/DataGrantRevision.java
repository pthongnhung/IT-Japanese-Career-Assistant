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
 * Lịch sử bất biến mọi quyết định cấp/rút quyền dữ liệu AI (AUX-003).
 */
@Entity
@Table(name = "data_grant_revision")
public class DataGrantRevision {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "grant_id", nullable = false, updatable = false)
    private UUID grantId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "revision", nullable = false, updatable = false)
    private int revision;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sources", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String sourcesJson;

    @Column(name = "purpose", nullable = false, updatable = false, length = 120)
    private String purpose;

    @Column(name = "provider", nullable = false, updatable = false, length = 120)
    private String provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, updatable = false, length = 16)
    private DataGrantDecision decision;

    @Column(name = "policy_version", nullable = false, updatable = false, length = 64)
    private String policyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DataGrantRevision() {
    }

    public DataGrantRevision(
            UUID id,
            UUID grantId,
            UUID userId,
            int revision,
            String sourcesJson,
            String purpose,
            String provider,
            DataGrantDecision decision,
            String policyVersion,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.grantId = Objects.requireNonNull(grantId, "grantId must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.revision = revision;
        this.sourcesJson = Objects.requireNonNull(sourcesJson, "sourcesJson must not be null");
        this.purpose = Objects.requireNonNull(purpose, "purpose must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.decision = Objects.requireNonNull(decision, "decision must not be null");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion must not be null");
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getGrantId() {
        return grantId;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getRevision() {
        return revision;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
