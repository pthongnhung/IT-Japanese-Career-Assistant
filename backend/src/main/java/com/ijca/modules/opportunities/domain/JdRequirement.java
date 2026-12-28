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
 * Một yêu cầu nháp trích xuất từ jd_version cùng câu trích nguyên văn và vị trí [startOffset, endOffset)
 * (chỉ số UTF-16 code unit khớp trực tiếp Java String.substring và JS String.slice).
 */
@Entity
@Table(name = "jd_requirement")
public class JdRequirement {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "jd_version_id", nullable = false, updatable = false)
    private UUID jdVersionId;

    @Column(name = "seq", nullable = false, updatable = false)
    private int seq;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false, length = 20)
    private JdRequirementCategory category;

    @Column(name = "criterion", nullable = false, updatable = false, length = 500)
    private String criterion;

    @Column(name = "quote", nullable = false, updatable = false, columnDefinition = "text")
    private String quote;

    @Column(name = "start_offset", updatable = false)
    private Integer startOffset;

    @Column(name = "end_offset", updatable = false)
    private Integer endOffset;

    @Column(name = "skill_code", updatable = false, length = 80)
    private String skillCode;

    @Column(name = "is_draft", nullable = false, updatable = false)
    private boolean draft = true;

    @Column(name = "source_requirement_id", updatable = false)
    private UUID sourceRequirementId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JdRequirement() {
        // Yêu cầu của JPA
    }

    public JdRequirement(
            UUID id,
            UUID userId,
            UUID jdVersionId,
            int seq,
            JdRequirementCategory category,
            String criterion,
            String quote,
            Integer startOffset,
            Integer endOffset,
            String skillCode,
            boolean draft,
            Instant createdAt
    ) {
        this(id, userId, jdVersionId, seq, category, criterion, quote, startOffset, endOffset, skillCode, draft, null, createdAt);
    }

    public JdRequirement(
            UUID id,
            UUID userId,
            UUID jdVersionId,
            int seq,
            JdRequirementCategory category,
            String criterion,
            String quote,
            Integer startOffset,
            Integer endOffset,
            String skillCode,
            boolean draft,
            UUID sourceRequirementId,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.jdVersionId = Objects.requireNonNull(jdVersionId, "jdVersionId must not be null");
        this.seq = seq;
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.criterion = Objects.requireNonNull(criterion, "criterion must not be null");
        this.quote = quote != null ? quote : "";
        this.startOffset = startOffset;
        this.endOffset = endOffset;
        this.skillCode = skillCode;
        this.draft = draft;
        this.sourceRequirementId = sourceRequirementId;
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

    public int getSeq() {
        return seq;
    }

    public JdRequirementCategory getCategory() {
        return category;
    }

    public String getCriterion() {
        return criterion;
    }

    public String getQuote() {
        return quote;
    }

    public Integer getStartOffset() {
        return startOffset;
    }

    public Integer getEndOffset() {
        return endOffset;
    }

    public String getSkillCode() {
        return skillCode;
    }

    public boolean isDraft() {
        return draft;
    }

    public UUID getSourceRequirementId() {
        return sourceRequirementId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
