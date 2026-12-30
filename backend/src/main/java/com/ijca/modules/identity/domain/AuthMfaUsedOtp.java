package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Chống dùng lại mã OTP 6 chữ số trong cùng khung thời gian TOTP cho tài khoản quản trị (T029).
 */
@Entity
@Table(name = "auth_mfa_used_otp")
public class AuthMfaUsedOtp {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "otp_hash", nullable = false, updatable = false, length = 64)
    private String otpHash;

    @Column(name = "time_step", nullable = false, updatable = false)
    private long timeStep;

    @Column(name = "used_at", nullable = false, updatable = false)
    private Instant usedAt;

    protected AuthMfaUsedOtp() {
    }

    public AuthMfaUsedOtp(UUID id, UUID userId, String otpHash, long timeStep, Instant usedAt) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.otpHash = Objects.requireNonNull(otpHash, "otpHash must not be null");
        this.timeStep = timeStep;
        this.usedAt = usedAt != null ? usedAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public long getTimeStep() {
        return timeStep;
    }

    public Instant getUsedAt() {
        return usedAt;
    }
}
