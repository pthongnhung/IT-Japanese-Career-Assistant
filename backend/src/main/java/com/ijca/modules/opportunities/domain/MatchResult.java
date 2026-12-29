package com.ijca.modules.opportunities.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Kết quả đối chiếu năng lực theo bằng chứng (T009, API-026, FR-JD-002, BR-014, BR-033).
 * Bất biến theo thời điểm thực thi: lưu chính xác phiên bản JD, hồ sơ, mục tiêu, rule_version,
 * tử số, mẫu số và score (NULL khi mẫu số bằng 0).
 */
@Entity
@Table(name = "match_result")
public class MatchResult {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "jd_version_id", nullable = false, updatable = false)
    private UUID jdVersionId;

    @Column(name = "jd_root_id", nullable = false, updatable = false)
    private UUID jdRootId;

    @Column(name = "profile_version_id", nullable = false, updatable = false)
    private UUID profileVersionId;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;

    @Column(name = "rule_version", nullable = false, updatable = false, length = 40)
    private String ruleVersion;

    @Column(name = "numerator", nullable = false, updatable = false, precision = 10, scale = 4)
    private BigDecimal numerator;

    @Column(name = "denominator", nullable = false, updatable = false, precision = 10, scale = 4)
    private BigDecimal denominator;

    @Column(name = "score", updatable = false, precision = 7, scale = 4)
    private BigDecimal score;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchResult() {
        // Yêu cầu của JPA
    }

    public MatchResult(
            UUID id,
            UUID userId,
            UUID jdVersionId,
            UUID jdRootId,
            UUID profileVersionId,
            UUID targetId,
            String ruleVersion,
            BigDecimal numerator,
            BigDecimal denominator,
            BigDecimal score,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.jdVersionId = Objects.requireNonNull(jdVersionId, "jdVersionId must not be null");
        this.jdRootId = Objects.requireNonNull(jdRootId, "jdRootId must not be null");
        this.profileVersionId = Objects.requireNonNull(profileVersionId, "profileVersionId must not be null");
        this.targetId = Objects.requireNonNull(targetId, "targetId must not be null");
        this.ruleVersion = Objects.requireNonNull(ruleVersion, "ruleVersion must not be null");
        this.numerator = Objects.requireNonNull(numerator, "numerator must not be null");
        this.denominator = Objects.requireNonNull(denominator, "denominator must not be null");
        this.score = score;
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

    public UUID getJdRootId() {
        return jdRootId;
    }

    public UUID getProfileVersionId() {
        return profileVersionId;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public String getRuleVersion() {
        return ruleVersion;
    }

    public BigDecimal getNumerator() {
        return numerator;
    }

    public BigDecimal getDenominator() {
        return denominator;
    }

    public BigDecimal getScore() {
        return score;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
