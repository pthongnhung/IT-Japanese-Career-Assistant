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

/**
 * Mục tiêu ứng tuyển gồm 4 trường bắt buộc theo FR-PRO-001 & OpenAPI API-011.
 * Mỗi chủ sở hữu có tối đa 1 mục tiêu isActive = true (Partial Unique Index trên PostgreSQL).
 */
@Entity
@Table(name = "career_target")
public class CareerTarget {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "role_code", nullable = false, updatable = false, length = 50)
    private String roleCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false, updatable = false, length = 20)
    private CareerLevel level;

    @Enumerated(EnumType.STRING)
    @Column(name = "japanese_level", nullable = false, updatable = false, length = 10)
    private JapaneseLevel japaneseLevel;

    @Column(name = "goal", nullable = false, updatable = false, length = 500)
    private String goal;

    @Column(name = "rev", nullable = false, updatable = false)
    private int rev;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CareerTarget() {
        // Yêu cầu của JPA
    }

    public CareerTarget(
            UUID id,
            UUID userId,
            String roleCode,
            CareerLevel level,
            JapaneseLevel japaneseLevel,
            String goal,
            int rev,
            boolean active,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.roleCode = Objects.requireNonNull(roleCode, "roleCode must not be null")
                .trim()
                .toUpperCase(Locale.ROOT);
        this.level = Objects.requireNonNull(level, "level must not be null");
        this.japaneseLevel = Objects.requireNonNull(japaneseLevel, "japaneseLevel must not be null");
        this.goal = Objects.requireNonNull(goal, "goal must not be null").trim();
        this.rev = rev;
        this.active = active;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public void deactivate() {
        this.active = false;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public CareerLevel getLevel() {
        return level;
    }

    public JapaneseLevel getJapaneseLevel() {
        return japaneseLevel;
    }

    public String getGoal() {
        return goal;
    }

    public int getRev() {
        return rev;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String toEtag() {
        return "\"v" + rev + "\"";
    }
}
