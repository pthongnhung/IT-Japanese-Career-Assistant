package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Phiên đăng nhập theo thiết bị (sid trong AccessJWT), hạn tuyệt đối tối đa 30 ngày.
 */
@Entity
@Table(name = "auth_session")
public class AuthSession {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "device_info", nullable = false, length = 255)
    private String deviceInfo;

    @Column(name = "ip_hash", length = 64)
    private String ipHash;

    @Column(name = "csrf_token_hash", nullable = false, length = 64)
    private String csrfTokenHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_active_at", nullable = false)
    private Instant lastActiveAt;

    @Column(name = "absolute_expires_at", nullable = false, updatable = false)
    private Instant absoluteExpiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoke_reason", length = 64)
    private String revokeReason;

    protected AuthSession() {
    }

    public AuthSession(
            UUID id,
            UUID userId,
            UUID familyId,
            String deviceInfo,
            String ipHash,
            String csrfTokenHash,
            Instant createdAt,
            Instant absoluteExpiresAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.familyId = Objects.requireNonNull(familyId, "familyId must not be null");
        this.deviceInfo = (deviceInfo == null || deviceInfo.isBlank()) ? "Web Browser" : deviceInfo.trim();
        if (this.deviceInfo.length() > 255) {
            this.deviceInfo = this.deviceInfo.substring(0, 255);
        }
        this.ipHash = ipHash;
        this.csrfTokenHash = Objects.requireNonNull(csrfTokenHash, "csrfTokenHash must not be null");
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.lastActiveAt = this.createdAt;
        this.absoluteExpiresAt = Objects.requireNonNull(absoluteExpiresAt, "absoluteExpiresAt must not be null");
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && absoluteExpiresAt.isAfter(now);
    }

    public void touchAndRotateCsrf(String newCsrfTokenHash, Instant now) {
        this.csrfTokenHash = Objects.requireNonNull(newCsrfTokenHash, "newCsrfTokenHash must not be null");
        this.lastActiveAt = now;
    }

    public void revoke(String reason, Instant now) {
        if (this.revokedAt == null) {
            this.revokedAt = now;
            this.revokeReason = reason;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getDeviceInfo() {
        return deviceInfo;
    }

    public String getIpHash() {
        return ipHash;
    }

    public String getCsrfTokenHash() {
        return csrfTokenHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastActiveAt() {
        return lastActiveAt;
    }

    public Instant getAbsoluteExpiresAt() {
        return absoluteExpiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public String getRevokeReason() {
        return revokeReason;
    }
}
