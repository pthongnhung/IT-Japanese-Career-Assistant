package com.ijca.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Thực thể tài khoản và định danh chủ sở hữu (id = ownerId / user_id).
 * Không trả passwordHash hoặc mfaSecretEncrypted ra ngoài tầng ứng dụng (SRS Ch. 14).
 */
@Entity
@Table(name = "account")
public class Account {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "email_key", nullable = false, unique = true, length = 254)
    private String emailKey;

    @Column(name = "password_hash", nullable = false, columnDefinition = "text")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AccountStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private AccountRole role;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "mfa_secret_encrypted", columnDefinition = "text")
    private String mfaSecretEncrypted;

    @Column(name = "terms_version", length = 64)
    private String termsVersion;

    @Column(name = "locale", nullable = false, length = 5)
    private String locale;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Account() {
        // Yêu cầu của JPA
    }

    public Account(
            UUID id,
            String emailKey,
            String passwordHash,
            AccountStatus status,
            Instant verifiedAt,
            Instant createdAt
    ) {
        this(id, emailKey, passwordHash, status, AccountRole.CANDIDATE, false, null, null, "vi", verifiedAt, createdAt);
    }

    public Account(
            UUID id,
            String emailKey,
            String passwordHash,
            AccountStatus status,
            AccountRole role,
            boolean mfaEnabled,
            String mfaSecretEncrypted,
            String termsVersion,
            String locale,
            Instant verifiedAt,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.emailKey = normalizeEmail(emailKey);
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.role = role != null ? role : AccountRole.CANDIDATE;
        this.mfaEnabled = mfaEnabled;
        this.mfaSecretEncrypted = mfaSecretEncrypted;
        this.termsVersion = termsVersion;
        this.locale = locale != null && !locale.isBlank() ? locale : "vi";
        this.verifiedAt = verifiedAt;
        Instant now = createdAt != null ? createdAt : Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static String normalizeEmail(String email) {
        Objects.requireNonNull(email, "email must not be null");
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public void activateVerified(Instant now) {
        this.status = AccountStatus.ACTIVE;
        this.verifiedAt = now;
        this.updatedAt = now;
    }

    public void changePasswordHash(String newPasswordHash, Instant now) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
        this.updatedAt = now;
    }

    public void configureAdminMfa(String secret, Instant now) {
        this.role = AccountRole.ADMIN;
        this.mfaEnabled = true;
        this.mfaSecretEncrypted = Objects.requireNonNull(secret, "secret must not be null");
        this.updatedAt = now;
    }

    public boolean requiresMfa() {
        return this.role == AccountRole.ADMIN || this.mfaEnabled;
    }

    public UUID getId() {
        return id;
    }

    public String getEmailKey() {
        return emailKey;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public AccountRole getRole() {
        return role;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public String getMfaSecretEncrypted() {
        return mfaSecretEncrypted;
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public String getLocale() {
        return locale;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
