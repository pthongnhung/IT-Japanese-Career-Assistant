-- =============================================================================
-- V5: Bảng lưu kết quả đối chiếu năng lực theo bằng chứng (match_result,
-- match_result_item) cho T009 (FR-JD-002, API-026, BR-007, BR-014, BR-033).
-- Module: opportunities. Không chỉnh sửa V1–V4.
-- =============================================================================

CREATE TABLE match_result (
    id                 UUID           NOT NULL DEFAULT gen_random_uuid(),
    user_id            UUID           NOT NULL,
    jd_version_id      UUID           NOT NULL,
    jd_root_id         UUID           NOT NULL,
    profile_version_id UUID           NOT NULL,
    target_id          UUID           NOT NULL,
    rule_version       VARCHAR(40)    NOT NULL,
    numerator          NUMERIC(10, 4) NOT NULL,
    denominator        NUMERIC(10, 4) NOT NULL,
    score              NUMERIC(7, 4)  NULL,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_match_result PRIMARY KEY (id),
    CONSTRAINT uq_match_result_id_user UNIQUE (id, user_id),
    CONSTRAINT fk_match_result_account
        FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT fk_match_result_jd_version_owner
        FOREIGN KEY (jd_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT fk_match_result_jd_root_owner
        FOREIGN KEY (jd_root_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT fk_match_result_profile_version_owner
        FOREIGN KEY (profile_version_id, user_id) REFERENCES profile_version (id, user_id),
    CONSTRAINT fk_match_result_target_owner
        FOREIGN KEY (target_id, user_id) REFERENCES career_target (id, user_id),
    CONSTRAINT chk_match_result_rule_version_not_blank CHECK (
        length(btrim(rule_version)) > 0
    ),
    CONSTRAINT chk_match_result_weights CHECK (
        numerator >= 0 AND denominator >= 0 AND numerator <= denominator
    ),
    CONSTRAINT chk_match_result_score CHECK (
        (denominator = 0 AND score IS NULL)
        OR (denominator > 0 AND score IS NOT NULL AND score >= 0 AND score <= 100)
    )
);

CREATE INDEX idx_match_result_user_jd_created
    ON match_result (user_id, jd_version_id, created_at DESC);

CREATE INDEX idx_match_result_user_profile
    ON match_result (user_id, profile_version_id);

CREATE TABLE match_result_item (
    id                    UUID          NOT NULL DEFAULT gen_random_uuid(),
    user_id               UUID          NOT NULL,
    match_result_id       UUID          NOT NULL,
    jd_requirement_id     UUID          NOT NULL,
    seq                   INTEGER       NOT NULL,
    category              VARCHAR(20)   NOT NULL,
    weight                NUMERIC(4, 2) NOT NULL,
    criterion             TEXT          NOT NULL,
    quote                 TEXT          NOT NULL,
    match_status          VARCHAR(30)   NOT NULL,
    fulfillment           NUMERIC(3, 2) NULL,
    priority_rank         INTEGER       NOT NULL,
    reason                TEXT          NOT NULL,
    matched_part          TEXT          NULL,
    missing_part          TEXT          NULL,
    verification_question TEXT          NULL,
    preparation_action    TEXT          NULL,
    evidences             JSONB         NOT NULL DEFAULT '[]'::jsonb,
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_match_result_item PRIMARY KEY (id),
    CONSTRAINT fk_match_item_result_owner
        FOREIGN KEY (match_result_id, user_id) REFERENCES match_result (id, user_id),
    CONSTRAINT fk_match_item_requirement_owner
        FOREIGN KEY (jd_requirement_id, user_id) REFERENCES jd_requirement (id, user_id),
    CONSTRAINT uq_match_item_result_req UNIQUE (match_result_id, jd_requirement_id),
    CONSTRAINT uq_match_item_result_seq UNIQUE (match_result_id, seq),
    CONSTRAINT chk_match_item_seq_positive CHECK (seq > 0),
    CONSTRAINT chk_match_item_category CHECK (
        category IN ('MUST', 'PREFERRED', 'UNCLEAR')
    ),
    CONSTRAINT chk_match_item_status CHECK (
        match_status IN ('MET', 'PARTIAL', 'MISSING_EVIDENCE', 'NEEDS_VERIFICATION', 'UNCLEAR')
    ),
    CONSTRAINT chk_match_item_weight_fulfillment CHECK (
        (category = 'MUST' AND weight = 2 AND fulfillment IN (0, 0.5, 1) AND match_status <> 'UNCLEAR')
        OR (category = 'PREFERRED' AND weight = 1 AND fulfillment IN (0, 0.5, 1) AND match_status <> 'UNCLEAR')
        OR (category = 'UNCLEAR' AND weight = 0 AND fulfillment IS NULL AND match_status = 'UNCLEAR')
    ),
    CONSTRAINT chk_match_item_criterion_not_blank CHECK (
        length(btrim(criterion)) > 0
    ),
    CONSTRAINT chk_match_item_reason_not_blank CHECK (
        length(btrim(reason)) > 0
    )
);

CREATE INDEX idx_match_result_item_user_match_priority
    ON match_result_item (user_id, match_result_id, priority_rank ASC, seq ASC);
