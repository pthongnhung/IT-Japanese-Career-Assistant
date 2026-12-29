package com.ijca.modules.opportunities.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Chi tiết phân rã từng yêu cầu JD trong một lần đối chiếu (T009, FR-JD-002).
 * Ràng buộc duy nhất (match_result_id, jd_requirement_id) bảo đảm mỗi yêu cầu đã duyệt chỉ tính một lần.
 */
@Entity
@Table(name = "match_result_item")
public class MatchResultItem {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "match_result_id", nullable = false, updatable = false)
    private UUID matchResultId;

    @Column(name = "jd_requirement_id", nullable = false, updatable = false)
    private UUID jdRequirementId;

    @Column(name = "seq", nullable = false, updatable = false)
    private int seq;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false, length = 20)
    private JdRequirementCategory category;

    @Column(name = "weight", nullable = false, updatable = false, precision = 4, scale = 2)
    private BigDecimal weight;

    @Column(name = "criterion", nullable = false, updatable = false, columnDefinition = "text")
    private String criterion;

    @Column(name = "quote", nullable = false, updatable = false, columnDefinition = "text")
    private String quote;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, updatable = false, length = 30)
    private JdMatchStatus matchStatus;

    @Column(name = "fulfillment", updatable = false, precision = 3, scale = 2)
    private BigDecimal fulfillment;

    @Column(name = "priority_rank", nullable = false, updatable = false)
    private int priorityRank;

    @Column(name = "reason", nullable = false, updatable = false, columnDefinition = "text")
    private String reason;

    @Column(name = "matched_part", updatable = false, columnDefinition = "text")
    private String matchedPart;

    @Column(name = "missing_part", updatable = false, columnDefinition = "text")
    private String missingPart;

    @Column(name = "verification_question", updatable = false, columnDefinition = "text")
    private String verificationQuestion;

    @Column(name = "preparation_action", updatable = false, columnDefinition = "text")
    private String preparationAction;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidences", nullable = false, updatable = false, columnDefinition = "jsonb")
    private String evidencesJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MatchResultItem() {
        // Yêu cầu của JPA
    }

    public MatchResultItem(
            UUID id,
            UUID userId,
            UUID matchResultId,
            UUID jdRequirementId,
            int seq,
            JdRequirementCategory category,
            BigDecimal weight,
            String criterion,
            String quote,
            JdMatchStatus matchStatus,
            BigDecimal fulfillment,
            int priorityRank,
            String reason,
            String matchedPart,
            String missingPart,
            String verificationQuestion,
            String preparationAction,
            String evidencesJson,
            Instant createdAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.matchResultId = Objects.requireNonNull(matchResultId, "matchResultId must not be null");
        this.jdRequirementId = Objects.requireNonNull(jdRequirementId, "jdRequirementId must not be null");
        this.seq = seq;
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.weight = Objects.requireNonNull(weight, "weight must not be null");
        this.criterion = Objects.requireNonNull(criterion, "criterion must not be null");
        this.quote = quote != null ? quote : "";
        this.matchStatus = Objects.requireNonNull(matchStatus, "matchStatus must not be null");
        this.fulfillment = fulfillment;
        this.priorityRank = priorityRank;
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
        this.matchedPart = matchedPart;
        this.missingPart = missingPart;
        this.verificationQuestion = verificationQuestion;
        this.preparationAction = preparationAction;
        this.evidencesJson = evidencesJson != null ? evidencesJson : "[]";
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getMatchResultId() {
        return matchResultId;
    }

    public UUID getJdRequirementId() {
        return jdRequirementId;
    }

    public int getSeq() {
        return seq;
    }

    public JdRequirementCategory getCategory() {
        return category;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public String getCriterion() {
        return criterion;
    }

    public String getQuote() {
        return quote;
    }

    public JdMatchStatus getMatchStatus() {
        return matchStatus;
    }

    public BigDecimal getFulfillment() {
        return fulfillment;
    }

    public int getPriorityRank() {
        return priorityRank;
    }

    public String getReason() {
        return reason;
    }

    public String getMatchedPart() {
        return matchedPart;
    }

    public String getMissingPart() {
        return missingPart;
    }

    public String getVerificationQuestion() {
        return verificationQuestion;
    }

    public String getPreparationAction() {
        return preparationAction;
    }

    public String getEvidencesJson() {
        return evidencesJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
