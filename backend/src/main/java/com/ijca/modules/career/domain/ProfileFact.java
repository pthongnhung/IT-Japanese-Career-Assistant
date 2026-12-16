package com.ijca.modules.career.domain;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Dữ kiện hồ sơ tổng quát có nguồn và trạng thái xác nhận theo SRS Chương 14.
 * confirmed mặc định FALSE; chỉ dữ kiện đã xác nhận mới dùng như khẳng định cá nhân.
 */
@Entity
@Table(name = "profile_fact")
public class ProfileFact {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "profile_version_id", nullable = false, updatable = false)
    private UUID profileVersionId;

    @Column(name = "field", nullable = false, updatable = false, length = 80)
    private String field;

    @Column(name = "fact_key", nullable = false, updatable = false, length = 120)
    private String factKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "value", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, updatable = false, length = 30)
    private FactSourceType sourceType;

    @Column(name = "source_id", updatable = false)
    private UUID sourceId;

    @Column(name = "locator", nullable = false, updatable = false, length = 255)
    private String locator;

    @Column(name = "confirmed", nullable = false, updatable = false)
    private boolean confirmed = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProfileFact() {
        // Yêu cầu của JPA
    }

    public ProfileFact(
            UUID id,
            UUID userId,
            UUID profileVersionId,
            String field,
            String factKey,
            String value,
            FactSourceType sourceType,
            UUID sourceId,
            String locator,
            boolean confirmed,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.profileVersionId = Objects.requireNonNull(profileVersionId, "profileVersionId must not be null");
        this.field = Objects.requireNonNull(field, "field must not be null").trim().toUpperCase(Locale.ROOT);
        this.factKey = Objects.requireNonNull(factKey, "factKey must not be null").trim().toLowerCase(Locale.ROOT);
        this.value = Objects.requireNonNull(value, "value must not be null");
        this.sourceType = sourceType != null ? sourceType : FactSourceType.SELF_DECLARED;
        this.sourceId = sourceId;
        this.locator = locator != null && !locator.isBlank() ? locator.trim() : "manual";
        this.confirmed = confirmed;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getProfileVersionId() {
        return profileVersionId;
    }

    public String getField() {
        return field;
    }

    public String getFactKey() {
        return factKey;
    }

    public String getValue() {
        return value;
    }

    public FactSourceType getSourceType() {
        return sourceType;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public String getLocator() {
        return locator;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
