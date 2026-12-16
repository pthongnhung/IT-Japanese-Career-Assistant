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
 * Dữ kiện dự án chuẩn hóa gắn với một profile_version cụ thể của chủ sở hữu.
 * - confirmed mặc định FALSE; chỉ đặt TRUE khi chủ hồ sơ xác nhận rõ ràng.
 * - result cho phép NULL (không tự bịa số liệu/thành tích).
 */
@Entity
@Table(name = "profile_project")
public class ProfileProject {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "profile_version_id", nullable = false, updatable = false)
    private UUID profileVersionId;

    @Column(name = "project_key", nullable = false, updatable = false, length = 120)
    private String projectKey;

    @Column(name = "name", nullable = false, updatable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_category", updatable = false, length = 30)
    private ProjectCategory projectCategory;

    @Column(name = "team_size", nullable = false, updatable = false)
    private int teamSize;

    @Column(name = "role_name", updatable = false, length = 120)
    private String roleName;

    @Column(name = "contribution", nullable = false, updatable = false, columnDefinition = "text")
    private String contribution;

    @Column(name = "result", updatable = false, columnDefinition = "text")
    private String result;

    @Column(name = "evidence_url", updatable = false, length = 500)
    private String evidenceUrl;

    @Column(name = "confirmed", nullable = false, updatable = false)
    private boolean confirmed = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProfileProject() {
        // Yêu cầu của JPA
    }

    public ProfileProject(
            UUID id,
            UUID userId,
            UUID profileVersionId,
            String projectKey,
            String name,
            ProjectCategory projectCategory,
            int teamSize,
            String roleName,
            String contribution,
            String result,
            String evidenceUrl,
            boolean confirmed,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.profileVersionId = Objects.requireNonNull(profileVersionId, "profileVersionId must not be null");
        this.projectKey = Objects.requireNonNull(projectKey, "projectKey must not be null")
                .trim()
                .toLowerCase(Locale.ROOT);
        this.name = Objects.requireNonNull(name, "name must not be null").trim();
        this.projectCategory = projectCategory;
        this.teamSize = teamSize;
        this.roleName = roleName != null ? roleName.trim() : null;
        this.contribution = Objects.requireNonNull(contribution, "contribution must not be null").trim();
        this.result = result != null ? result.trim() : null;
        this.evidenceUrl = evidenceUrl != null ? evidenceUrl.trim() : null;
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

    public String getProjectKey() {
        return projectKey;
    }

    public String getName() {
        return name;
    }

    public ProjectCategory getProjectCategory() {
        return projectCategory;
    }

    public int getTeamSize() {
        return teamSize;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getContribution() {
        return contribution;
    }

    public String getResult() {
        return result;
    }

    public String getEvidenceUrl() {
        return evidenceUrl;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
