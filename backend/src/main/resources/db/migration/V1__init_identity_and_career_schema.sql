-- =============================================================================
-- V1: Khởi tạo lược đồ cốt lõi cho T002 (Identity & Career)
-- Công nghệ: PostgreSQL 16 | Kiến trúc: Modular Monolith
-- Tham chiếu: SRS Chương 9, 14, 15 & OpenAPI (API-010, API-011, API-012)
-- Lưu ý: Chỉ chứa DDL schema dùng chung giữa các môi trường, KHÔNG chứa seed data.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. ACCOUNT (Module: identity)
-- Định danh tài khoản và mã chủ sở hữu (id = ownerId / user_id)
-- -----------------------------------------------------------------------------
CREATE TABLE account (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    email_key     VARCHAR(254) NOT NULL,
    password_hash TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    verified_at   TIMESTAMPTZ  NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_account PRIMARY KEY (id),
    CONSTRAINT uq_account_email_key UNIQUE (email_key),
    CONSTRAINT chk_account_email_normalized CHECK (
        char_length(BTRIM(email_key)) > 0
        AND email_key = LOWER(BTRIM(email_key))
    ),
    CONSTRAINT chk_account_password_hash_not_blank CHECK (char_length(BTRIM(password_hash)) > 0),
    CONSTRAINT chk_account_status CHECK (status IN ('PENDING', 'ACTIVE', 'LOCKED', 'DELETED'))
);

-- -----------------------------------------------------------------------------
-- 2. PREFERENCE (Module: identity)
-- Tùy chọn ngôn ngữ song ngữ (VI/JA) độc lập và múi giờ IANA (quan hệ 1-1)
-- -----------------------------------------------------------------------------
CREATE TABLE preference (
    id            UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL,
    ui_lang       VARCHAR(5)  NOT NULL DEFAULT 'vi',
    task_lang     VARCHAR(5)  NOT NULL DEFAULT 'ja',
    feedback_lang VARCHAR(5)  NOT NULL DEFAULT 'vi',
    zone          VARCHAR(64) NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    rev           INTEGER     NOT NULL DEFAULT 1,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_preference PRIMARY KEY (id),
    CONSTRAINT uq_preference_user_id UNIQUE (user_id),
    CONSTRAINT fk_preference_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT chk_preference_ui_lang CHECK (ui_lang IN ('vi', 'ja')),
    CONSTRAINT chk_preference_task_lang CHECK (task_lang IN ('vi', 'ja')),
    CONSTRAINT chk_preference_feedback_lang CHECK (feedback_lang IN ('vi', 'ja')),
    CONSTRAINT chk_preference_zone_not_blank CHECK (char_length(BTRIM(zone)) > 0),
    CONSTRAINT chk_preference_rev_positive CHECK (rev > 0)
);

-- -----------------------------------------------------------------------------
-- 3. CAREER_TARGET (Module: career)
-- Mục tiêu ứng tuyển (4 trường bắt buộc theo FR-PRO-001 & OpenAPI API-011)
-- Hỗ trợ lưu lịch sử mục tiêu cũ, tối đa 1 mục tiêu đang hoạt động trên mỗi user.
-- -----------------------------------------------------------------------------
CREATE TABLE career_target (
    id             UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL,
    role_code      VARCHAR(50)  NOT NULL,
    level          VARCHAR(20)  NOT NULL,
    japanese_level VARCHAR(10)  NOT NULL,
    goal           VARCHAR(500) NOT NULL,
    rev            INTEGER      NOT NULL DEFAULT 1,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_career_target PRIMARY KEY (id),
    CONSTRAINT fk_career_target_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_career_target_user_rev UNIQUE (user_id, rev),
    -- Ràng buộc phụ phục vụ Composite FK đảm bảo profile_version cùng chủ sở hữu
    CONSTRAINT uq_career_target_id_user UNIQUE (id, user_id),
    CONSTRAINT chk_career_target_role_code_not_blank CHECK (
        char_length(BTRIM(role_code)) > 0
        AND role_code = UPPER(BTRIM(role_code))
    ),
    CONSTRAINT chk_career_target_level CHECK (
        level IN ('INTERN', 'FRESHER', 'JUNIOR', 'MIDDLE', 'SENIOR')
    ),
    CONSTRAINT chk_career_target_japanese_level CHECK (
        japanese_level IN ('NONE', 'N5', 'N4', 'N3', 'N2', 'N1')
    ),
    CONSTRAINT chk_career_target_goal_length CHECK (
        char_length(BTRIM(goal)) BETWEEN 5 AND 500
    ),
    CONSTRAINT chk_career_target_rev_positive CHECK (rev > 0)
);

-- Partial Unique Index: mỗi chủ sở hữu chỉ có tối đa 1 career_target đang active
CREATE UNIQUE INDEX uq_career_target_active_user
    ON career_target (user_id)
    WHERE is_active = TRUE;

-- -----------------------------------------------------------------------------
-- 4. PROFILE_VERSION (Module: career)
-- Phiên bản hồ sơ bất biến (Immutable Append-Only Versioning theo BR-008 & SRS Ch. 14).
-- Nguồn dữ liệu chuẩn hóa là profile_project & profile_fact; snapshot JSONB là
-- ảnh chụp bất biến được tạo tại thời điểm chốt phiên bản.
-- -----------------------------------------------------------------------------
CREATE TABLE profile_version (
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL,
    rev        INTEGER     NOT NULL DEFAULT 1,
    target_id  UUID        NULL,
    parent_id  UUID        NULL,
    is_current BOOLEAN     NOT NULL DEFAULT TRUE,
    snapshot   JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_profile_version PRIMARY KEY (id),
    CONSTRAINT fk_profile_version_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_profile_version_user_rev UNIQUE (user_id, rev),
    -- Ràng buộc phụ phục vụ Composite FK cho phiên bản cha, profile_project và profile_fact
    CONSTRAINT uq_profile_version_id_user UNIQUE (id, user_id),
    -- Composite FK: target_id (nếu có) bắt buộc thuộc cùng user_id
    CONSTRAINT fk_profile_version_target_owner
        FOREIGN KEY (target_id, user_id) REFERENCES career_target (id, user_id),
    -- Composite FK: parent_id (nếu có) bắt buộc thuộc cùng user_id
    CONSTRAINT fk_profile_version_parent_owner
        FOREIGN KEY (parent_id, user_id) REFERENCES profile_version (id, user_id),
    CONSTRAINT chk_profile_version_rev_positive CHECK (rev > 0),
    CONSTRAINT chk_profile_version_not_self_parent CHECK (parent_id IS NULL OR parent_id <> id),
    CONSTRAINT chk_profile_version_snapshot_object CHECK (jsonb_typeof(snapshot) = 'object')
);

-- Partial Unique Index: mỗi chủ sở hữu chỉ có tối đa 1 phiên bản hồ sơ hiện hành
CREATE UNIQUE INDEX uq_profile_version_current_user
    ON profile_version (user_id)
    WHERE is_current = TRUE;

-- Tối ưu lịch sử phiên bản hồ sơ theo thời gian giảm dần của từng user
CREATE INDEX idx_profile_version_user_created
    ON profile_version (user_id, created_at DESC);

-- Trigger bảo vệ tính bất biến của profile_version: chỉ cho phép cập nhật cờ is_current
CREATE OR REPLACE FUNCTION enforce_profile_version_immutability()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.id IS DISTINCT FROM OLD.id
        OR NEW.user_id IS DISTINCT FROM OLD.user_id
        OR NEW.rev IS DISTINCT FROM OLD.rev
        OR NEW.target_id IS DISTINCT FROM OLD.target_id
        OR NEW.parent_id IS DISTINCT FROM OLD.parent_id
        OR NEW.snapshot IS DISTINCT FROM OLD.snapshot
        OR NEW.created_at IS DISTINCT FROM OLD.created_at
    THEN
        RAISE EXCEPTION 'profile_version content is immutable; only is_current may be updated';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_profile_version_immutable
    BEFORE UPDATE ON profile_version
    FOR EACH ROW
    EXECUTE FUNCTION enforce_profile_version_immutability();

-- -----------------------------------------------------------------------------
-- 5. PROFILE_PROJECT (Module: career)
-- Dữ kiện dự án chuẩn hóa gắn theo phiên bản hồ sơ và chủ sở hữu.
-- confirmed mặc định FALSE; result cho phép NULL (không tự bịa số liệu).
-- -----------------------------------------------------------------------------
CREATE TABLE profile_project (
    id                 UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id            UUID         NOT NULL,
    profile_version_id UUID         NOT NULL,
    project_key        VARCHAR(120) NOT NULL,
    name               VARCHAR(200) NOT NULL,
    project_category   VARCHAR(30)  NULL,
    team_size          INTEGER      NOT NULL DEFAULT 1,
    role_name          VARCHAR(120) NULL,
    contribution       TEXT         NOT NULL,
    result             TEXT         NULL,
    evidence_url       VARCHAR(500) NULL,
    confirmed          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_profile_project PRIMARY KEY (id),
    -- Composite FK: dự án bắt buộc cùng user_id với profile_version chứa nó
    CONSTRAINT fk_profile_project_version_owner
        FOREIGN KEY (profile_version_id, user_id) REFERENCES profile_version (id, user_id),
    CONSTRAINT uq_profile_project_version_key UNIQUE (profile_version_id, project_key),
    CONSTRAINT chk_profile_project_key_not_blank CHECK (
        char_length(BTRIM(project_key)) > 0
        AND project_key = LOWER(BTRIM(project_key))
    ),
    CONSTRAINT chk_profile_project_name_not_blank CHECK (char_length(BTRIM(name)) > 0),
    CONSTRAINT chk_profile_project_category CHECK (
        project_category IS NULL
        OR project_category IN ('ACADEMIC', 'PERSONAL', 'TEAM')
    ),
    CONSTRAINT chk_profile_project_team_size_positive CHECK (team_size >= 1),
    CONSTRAINT chk_profile_project_role_not_blank CHECK (
        role_name IS NULL OR char_length(BTRIM(role_name)) > 0
    ),
    CONSTRAINT chk_profile_project_contribution_not_blank CHECK (char_length(BTRIM(contribution)) > 0),
    CONSTRAINT chk_profile_project_result_not_blank CHECK (
        result IS NULL OR char_length(BTRIM(result)) > 0
    ),
    -- FR-PRO-002 & OpenAPI API-012: URL bằng chứng (nếu có) phải là HTTPS
    CONSTRAINT chk_profile_project_evidence_https CHECK (
        evidence_url IS NULL OR evidence_url LIKE 'https://%'
    )
);

CREATE INDEX idx_profile_project_user_version
    ON profile_project (user_id, profile_version_id);

-- -----------------------------------------------------------------------------
-- 6. PROFILE_FACT (Module: career)
-- Dữ kiện hồ sơ tổng quát có nguồn & trạng thái xác nhận (SRS Ch. 14).
-- -----------------------------------------------------------------------------
CREATE TABLE profile_fact (
    id                 UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id            UUID         NOT NULL,
    profile_version_id UUID         NOT NULL,
    field              VARCHAR(80)  NOT NULL,
    fact_key           VARCHAR(120) NOT NULL,
    value              JSONB        NOT NULL,
    source_type        VARCHAR(30)  NOT NULL DEFAULT 'SELF_DECLARED',
    source_id          UUID         NULL,
    locator            VARCHAR(255) NOT NULL DEFAULT 'manual',
    confirmed          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_profile_fact PRIMARY KEY (id),
    -- Composite FK: dữ kiện bắt buộc cùng user_id với profile_version chứa nó
    CONSTRAINT fk_profile_fact_version_owner
        FOREIGN KEY (profile_version_id, user_id) REFERENCES profile_version (id, user_id),
    CONSTRAINT uq_profile_fact_version_field_key UNIQUE (profile_version_id, field, fact_key),
    CONSTRAINT chk_profile_fact_field_not_blank CHECK (
        char_length(BTRIM(field)) > 0
        AND field = UPPER(BTRIM(field))
    ),
    CONSTRAINT chk_profile_fact_key_not_blank CHECK (
        char_length(BTRIM(fact_key)) > 0
        AND fact_key = LOWER(BTRIM(fact_key))
    ),
    CONSTRAINT chk_profile_fact_source_type CHECK (
        source_type IN ('SELF_DECLARED', 'IMPORTED_DOCUMENT', 'GITHUB', 'PROJECT')
    ),
    CONSTRAINT chk_profile_fact_locator_not_blank CHECK (char_length(BTRIM(locator)) > 0)
);

CREATE INDEX idx_profile_fact_user_version_confirmed
    ON profile_fact (user_id, profile_version_id, confirmed);
