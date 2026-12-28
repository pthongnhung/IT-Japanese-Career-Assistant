-- =============================================================================
-- V4: Bổ sung liên kết phiên bản cha (parent_id), truy vết dòng nguồn
-- (source_requirement_id) và bảng lịch sử quyết định duyệt từng dòng
-- (jd_requirement_decision) cho T008 (AUX-013 PUT /api/v1/job-descriptions/{id}/requirements).
-- Module: opportunities. Không chỉnh sửa V1–V3.
-- =============================================================================

-- 1. Liên kết phiên bản cha trên jd_version (v1 -> v2 -> v3) với cô lập chủ sở hữu
ALTER TABLE jd_version
    ADD COLUMN parent_id UUID NULL;

ALTER TABLE jd_version
    ADD CONSTRAINT fk_jd_version_parent_owner
        FOREIGN KEY (parent_id, user_id) REFERENCES jd_version (id, user_id);

CREATE INDEX idx_jd_version_root_rev
    ON jd_version (user_id, root_id, rev DESC);

-- 2. Ràng buộc duy nhất (id, user_id) và liên kết dòng nguồn trên jd_requirement
ALTER TABLE jd_requirement
    ADD CONSTRAINT uq_jd_requirement_id_user UNIQUE (id, user_id);

ALTER TABLE jd_requirement
    ADD COLUMN source_requirement_id UUID NULL;

ALTER TABLE jd_requirement
    ADD CONSTRAINT fk_jd_requirement_source_owner
        FOREIGN KEY (source_requirement_id, user_id) REFERENCES jd_requirement (id, user_id);

-- 3. Bảng lịch sử quyết định duyệt từng dòng cho mỗi phiên bản đã duyệt (bất biến)
CREATE TABLE jd_requirement_decision (
    id                    UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id               UUID        NOT NULL,
    jd_version_id         UUID        NOT NULL,
    base_version_id       UUID        NOT NULL,
    seq                   INTEGER     NOT NULL,
    source_requirement_id UUID        NULL,
    target_requirement_id UUID        NULL,
    decision              VARCHAR(20) NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_jd_requirement_decision PRIMARY KEY (id),
    CONSTRAINT fk_jd_req_decision_version_owner
        FOREIGN KEY (jd_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT fk_jd_req_decision_base_owner
        FOREIGN KEY (base_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT fk_jd_req_decision_source_owner
        FOREIGN KEY (source_requirement_id, user_id) REFERENCES jd_requirement (id, user_id),
    CONSTRAINT fk_jd_req_decision_target_owner
        FOREIGN KEY (target_requirement_id, user_id) REFERENCES jd_requirement (id, user_id),
    CONSTRAINT uq_jd_req_decision_version_seq UNIQUE (jd_version_id, seq),
    CONSTRAINT chk_jd_req_decision_seq_positive CHECK (seq > 0),
    CONSTRAINT chk_jd_req_decision_type CHECK (
        decision IN ('CONFIRMED', 'EDITED', 'REMOVED', 'ADDED')
    ),
    CONSTRAINT chk_jd_req_decision_links CHECK (
        (decision = 'REMOVED' AND source_requirement_id IS NOT NULL AND target_requirement_id IS NULL)
        OR (decision = 'ADDED' AND source_requirement_id IS NULL AND target_requirement_id IS NOT NULL)
        OR (decision IN ('CONFIRMED', 'EDITED') AND source_requirement_id IS NOT NULL AND target_requirement_id IS NOT NULL)
    )
);

CREATE INDEX idx_jd_req_decision_user_version_seq
    ON jd_requirement_decision (user_id, jd_version_id, seq);
