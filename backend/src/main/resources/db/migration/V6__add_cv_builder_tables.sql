-- =============================================================================
-- V6: Bảng kho mẫu CV (cv_template), CV (cv) và phiên bản CV bất biến
-- (cv_version) cho T010 (FR-CV-003, UC-008, API-019, AUX-009, AUX-026,
-- BR-007, BR-008, BR-016, TC-037, TC-038).
-- Module: documents. Không chỉnh sửa V1–V5.
-- =============================================================================

CREATE TABLE cv_template (
    id                      UUID         NOT NULL,
    code                    VARCHAR(60)  NOT NULL,
    name_vi                 VARCHAR(150) NOT NULL,
    name_ja                 VARCHAR(150) NOT NULL,
    description_vi          TEXT         NOT NULL,
    description_ja          TEXT         NOT NULL,
    supports_vi             BOOLEAN      NOT NULL DEFAULT FALSE,
    supports_ja             BOOLEAN      NOT NULL DEFAULT FALSE,
    status                  VARCHAR(20)  NOT NULL DEFAULT 'PUBLISHED',
    version                 INTEGER      NOT NULL DEFAULT 1,
    replacement_template_id UUID         NULL,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_cv_template PRIMARY KEY (id),
    CONSTRAINT uq_cv_template_code UNIQUE (code),
    CONSTRAINT fk_cv_template_replacement
        FOREIGN KEY (replacement_template_id) REFERENCES cv_template (id),
    CONSTRAINT chk_cv_template_code_not_blank CHECK (length(btrim(code)) > 0),
    CONSTRAINT chk_cv_template_status CHECK (status IN ('PUBLISHED', 'DEPRECATED')),
    CONSTRAINT chk_cv_template_version_positive CHECK (version > 0),
    CONSTRAINT chk_cv_template_at_least_one_lang CHECK (supports_vi OR supports_ja)
);

-- Seed kho mẫu CV phiên bản chuẩn cho T010 (gồm mẫu song ngữ, mẫu chỉ hỗ trợ JA cho TC-038 và mẫu ngừng dùng cho 409)
INSERT INTO cv_template (
    id, code, name_vi, name_ja, description_vi, description_ja,
    supports_vi, supports_ja, status, version, replacement_template_id
) VALUES
(
    '00000000-0000-4000-a000-000000000001',
    'it-standard-bilingual-v1',
    'CV IT Chuẩn song ngữ (Việt / Nhật)',
    'ITエンジニア標準CV（日越対応）',
    'Bố cục tối giản theo bằng chứng xác nhận, tách riêng dự án học tập và kinh nghiệm đi làm, hỗ trợ cả tiếng Việt và tiếng Nhật.',
    '確認済み根拠に基づくシンプル構成。学習・個人プロジェクトと実務経験を明確に分離し、日本語・ベトナム語の両方に対応。',
    TRUE, TRUE, 'PUBLISHED', 1, NULL
),
(
    '00000000-0000-4000-a000-000000000002',
    'rirekisho-jp-v1',
    'Rirekisho chuẩn Nhật Bản (Chỉ tiếng Nhật)',
    '日本式履歴書（日本語専用）',
    'Mẫu sơ yếu lý lịch Rirekisho theo định dạng doanh nghiệp Nhật Bản, chỉ hỗ trợ ngôn ngữ tác vụ tiếng Nhật (ja).',
    '日本企業向けJIS規格ベースの履歴書テンプレート。作成言語は日本語（ja）のみ対応。',
    FALSE, TRUE, 'PUBLISHED', 1, NULL
),
(
    '00000000-0000-4000-a000-000000000003',
    'shokumu-jp-v1',
    'Shokumukeirekisho IT (Chỉ tiếng Nhật)',
    'IT職務経歴書（日本語専用）',
    'Mẫu mô tả dự án và kỹ năng kỹ thuật theo chuẩn Nhật Bản, chỉ hỗ trợ ngôn ngữ tác vụ tiếng Nhật (ja).',
    '担当プロジェクト・技術実績を整理する日本企業向け職務経歴書。作成言語は日本語（ja）のみ対応。',
    FALSE, TRUE, 'PUBLISHED', 1, NULL
),
(
    '00000000-0000-4000-a000-000000000004',
    'it-legacy-v0',
    'Mẫu CV IT bản cũ (Đã ngừng sử dụng)',
    '旧版IT履歴書テンプレート（廃止済み）',
    'Mẫu cũ đã ngừng phát hành. Vui lòng chuyển sang mẫu CV IT Chuẩn song ngữ (v1).',
    'この旧テンプレートは提供を終了しました。ITエンジニア標準CV（v1）をご利用ください。',
    TRUE, TRUE, 'DEPRECATED', 1, '00000000-0000-4000-a000-000000000001'
);

CREATE TABLE cv (
    id                 UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id            UUID         NOT NULL,
    name               VARCHAR(100) NOT NULL,
    current_version_id UUID         NULL,
    archived_at        TIMESTAMPTZ  NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_cv PRIMARY KEY (id),
    CONSTRAINT uq_cv_id_user UNIQUE (id, user_id),
    CONSTRAINT fk_cv_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT chk_cv_name_length CHECK (
        length(btrim(name)) >= 1 AND char_length(name) <= 100
    )
);

CREATE INDEX idx_cv_user_updated_id
    ON cv (user_id, updated_at DESC, id DESC)
    WHERE archived_at IS NULL;

CREATE TABLE cv_version (
    id                 UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id            UUID        NOT NULL,
    cv_id              UUID        NOT NULL,
    rev                INTEGER     NOT NULL,
    parent_id          UUID        NULL,
    profile_version_id UUID        NOT NULL,
    jd_version_id      UUID        NULL,
    template_id        UUID        NOT NULL,
    task_lang          VARCHAR(5)  NOT NULL,
    content            JSONB       NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_cv_version PRIMARY KEY (id),
    CONSTRAINT uq_cv_version_cv_rev UNIQUE (cv_id, rev),
    CONSTRAINT uq_cv_version_id_user UNIQUE (id, user_id),
    CONSTRAINT uq_cv_version_id_cv_user UNIQUE (id, cv_id, user_id),
    CONSTRAINT fk_cv_version_account
        FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT fk_cv_version_cv_owner
        FOREIGN KEY (cv_id, user_id) REFERENCES cv (id, user_id),
    CONSTRAINT fk_cv_version_parent_owner
        FOREIGN KEY (parent_id, user_id) REFERENCES cv_version (id, user_id),
    CONSTRAINT fk_cv_version_profile_owner
        FOREIGN KEY (profile_version_id, user_id) REFERENCES profile_version (id, user_id),
    CONSTRAINT fk_cv_version_jd_owner
        FOREIGN KEY (jd_version_id, user_id) REFERENCES jd_version (id, user_id),
    CONSTRAINT fk_cv_version_template
        FOREIGN KEY (template_id) REFERENCES cv_template (id),
    CONSTRAINT chk_cv_version_rev_positive CHECK (rev > 0),
    CONSTRAINT chk_cv_version_task_lang CHECK (task_lang IN ('vi', 'ja'))
);

ALTER TABLE cv
    ADD CONSTRAINT fk_cv_current_version_owner
        FOREIGN KEY (current_version_id, id, user_id)
        REFERENCES cv_version (id, cv_id, user_id)
        DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX idx_cv_version_user_cv_rev
    ON cv_version (user_id, cv_id, rev DESC);
