-- =============================================================================
-- V3: Bảng lưu trữ nguyên văn JD, danh sách yêu cầu trích xuất dạng nháp và
-- trạng thái tác vụ trích xuất cho T007 (Module: opportunities).
-- Tham chiếu: SRS Chương 14, FR-JD-001, UC-010, BR-004/005/006/018/029,
--             API-025 (POST /api/v1/job-descriptions) và API-015 (GET /api/v1/jobs/{id}).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. JD_VERSION (Module: opportunities)
-- Lưu nguyên văn nội dung JD do ứng viên dán (không chỉnh sửa/cắt khoảng trắng/xuống dòng).
-- approved_at để NULL ở T007 (mọi bản trích ở trạng thái nháp đến T008).
-- -----------------------------------------------------------------------------
CREATE TABLE jd_version (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id       UUID         NOT NULL,
    root_id       UUID         NOT NULL,
    rev           INTEGER      NOT NULL DEFAULT 1,
    original_text TEXT         NOT NULL,
    source_url    VARCHAR(500) NULL,
    task_lang     VARCHAR(5)   NOT NULL,
    feedback_lang VARCHAR(5)   NOT NULL,
    approved_at   TIMESTAMPTZ  NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_jd_version PRIMARY KEY (id),
    CONSTRAINT fk_jd_version_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_jd_version_root_rev UNIQUE (root_id, rev),
    CONSTRAINT uq_jd_version_id_user UNIQUE (id, user_id),
    CONSTRAINT chk_jd_version_rev_positive CHECK (rev > 0),
    CONSTRAINT chk_jd_version_text_length CHECK (
        char_length(original_text) BETWEEN 50 AND 30000
        AND char_length(BTRIM(original_text)) > 0
    ),
    CONSTRAINT chk_jd_version_source_url_https CHECK (
        source_url IS NULL OR source_url LIKE 'https://%'
    ),
    CONSTRAINT chk_jd_version_task_lang CHECK (task_lang IN ('vi', 'ja')),
    CONSTRAINT chk_jd_version_feedback_lang CHECK (feedback_lang IN ('vi', 'ja'))
);

CREATE INDEX idx_jd_version_user_created
    ON jd_version (user_id, created_at DESC);

-- -----------------------------------------------------------------------------
-- 2. JD_REQUIREMENT (Module: opportunities)
-- Từng yêu cầu nháp tách từ jd_version cùng câu trích nguyên văn và vị trí (start_offset, end_offset).
-- Ràng buộc toàn vẹn:
-- - MUST / PREFERRED bắt buộc có câu trích và đoạn vị trí hợp lệ trong original_text.
-- - Chỉ mục UNCLEAR thiếu thông tin (ví dụ JD không nhắc JLPT) mới được để quote = '' và offset NULL.
-- -----------------------------------------------------------------------------
CREATE TABLE jd_requirement (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id       UUID         NOT NULL,
    jd_version_id UUID         NOT NULL,
    seq           INTEGER      NOT NULL,
    category      VARCHAR(20)  NOT NULL,
    criterion     VARCHAR(500) NOT NULL,
    quote         TEXT         NOT NULL,
    start_offset  INTEGER      NULL,
    end_offset    INTEGER      NULL,
    skill_code    VARCHAR(80)  NULL,
    is_draft      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_jd_requirement PRIMARY KEY (id),
    CONSTRAINT fk_jd_requirement_version_owner
        FOREIGN KEY (jd_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT uq_jd_requirement_version_seq UNIQUE (jd_version_id, seq),
    CONSTRAINT chk_jd_requirement_seq_positive CHECK (seq > 0),
    CONSTRAINT chk_jd_requirement_category CHECK (category IN ('MUST', 'PREFERRED', 'UNCLEAR')),
    CONSTRAINT chk_jd_requirement_criterion_not_blank CHECK (char_length(BTRIM(criterion)) > 0),
    CONSTRAINT chk_jd_requirement_span_integrity CHECK (
        (start_offset IS NULL AND end_offset IS NULL AND quote = '' AND category = 'UNCLEAR')
        OR (
            start_offset IS NOT NULL
            AND end_offset IS NOT NULL
            AND start_offset >= 0
            AND end_offset > start_offset
            AND char_length(quote) > 0
        )
    )
);

CREATE INDEX idx_jd_requirement_user_version_seq
    ON jd_requirement (user_id, jd_version_id, seq);

-- -----------------------------------------------------------------------------
-- 3. JD_EXTRACTION_JOB (Module: opportunities)
-- Bảng theo dõi trạng thái tác vụ trích xuất JD phục vụ API-025 (202 Accepted) và
-- API-015 (GET /api/v1/jobs/{id}) trong giai đoạn trước khi có dịch vụ ai_job dùng chung.
-- -----------------------------------------------------------------------------
CREATE TABLE jd_extraction_job (
    id            UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL,
    jd_version_id UUID        NOT NULL,
    state         VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    error_code    VARCHAR(80) NULL,
    retry_after   INTEGER     NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_jd_extraction_job PRIMARY KEY (id),
    CONSTRAINT fk_jd_extraction_job_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT fk_jd_extraction_job_version_owner
        FOREIGN KEY (jd_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT chk_jd_extraction_job_state CHECK (
        state IN ('QUEUED', 'RUNNING', 'VALIDATING', 'RETRY_WAIT', 'RECONCILING', 'SUCCEEDED', 'FAILED', 'CANCELLED')
    ),
    CONSTRAINT chk_jd_extraction_job_retry_after CHECK (retry_after IS NULL OR retry_after >= 0)
);

CREATE INDEX idx_jd_extraction_job_user_created
    ON jd_extraction_job (user_id, created_at DESC);
