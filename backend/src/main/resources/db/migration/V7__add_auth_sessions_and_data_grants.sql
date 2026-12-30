-- =============================================================================
-- V7: Bổ sung lược đồ Xác thực, Phiên/Refresh Rotation, MFA Quản trị,
--     Email Outbox và Quản lý Quyền dữ liệu AI (Sprint S1: T027–T033, T013, T037)
-- Tham chiếu: FR-AUTH-001..007, FR-DATA-001, API-001..008, AUX-001/002/003/030
-- Quy tắc: Chỉ bổ sung (append-only), KHÔNG sửa migration V1–V6 đã áp dụng.
-- =============================================================================

-- 1. Mở rộng bảng account cho vai trò, MFA quản trị (T029), điều khoản và ngôn ngữ đăng ký
ALTER TABLE account
    ADD COLUMN role                 VARCHAR(20) NOT NULL DEFAULT 'CANDIDATE',
    ADD COLUMN mfa_enabled          BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN mfa_secret_encrypted TEXT        NULL,
    ADD COLUMN terms_version        VARCHAR(64) NULL,
    ADD COLUMN locale               VARCHAR(5)  NOT NULL DEFAULT 'vi';

ALTER TABLE account
    ADD CONSTRAINT chk_account_role CHECK (role IN ('CANDIDATE', 'ADMIN')),
    ADD CONSTRAINT chk_account_locale CHECK (locale IN ('vi', 'ja'));

-- 2. AUTH_TOKEN: mã một lần cho xác minh email (API-002) và đặt lại mật khẩu (API-007)
-- Chỉ lưu SHA-256 hash của token, tuyệt đối không lưu token thô
CREATE TABLE auth_token (
    id          UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL,
    purpose     VARCHAR(30) NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_auth_token PRIMARY KEY (id),
    CONSTRAINT fk_auth_token_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_auth_token_hash UNIQUE (token_hash),
    CONSTRAINT chk_auth_token_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    CONSTRAINT chk_auth_token_hash_len CHECK (char_length(token_hash) = 64)
);

CREATE INDEX idx_auth_token_user_purpose
    ON auth_token (user_id, purpose, created_at DESC);

-- 3. AUTH_SESSION: quản lý phiên & thiết bị (sid trong JWT, hạn tuyệt đối tối đa 30 ngày)
CREATE TABLE auth_session (
    id                  UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL,
    family_id           UUID         NOT NULL,
    device_info         VARCHAR(255) NOT NULL DEFAULT 'Web Browser',
    ip_hash             VARCHAR(64)  NULL,
    csrf_token_hash     VARCHAR(64)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_active_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    absolute_expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at          TIMESTAMPTZ  NULL,
    revoke_reason       VARCHAR(64)  NULL,

    CONSTRAINT pk_auth_session PRIMARY KEY (id),
    CONSTRAINT fk_auth_session_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_auth_session_id_user UNIQUE (id, user_id),
    CONSTRAINT chk_auth_session_expiry CHECK (absolute_expires_at > created_at)
);

CREATE INDEX idx_auth_session_user_active
    ON auth_session (user_id, revoked_at, last_active_at DESC);

CREATE INDEX idx_auth_session_family
    ON auth_session (family_id);

-- 4. AUTH_REFRESH_TOKEN: xoay vòng Refresh Token (TC-007) & phát hiện dùng lại (TC-008)
CREATE TABLE auth_refresh_token (
    id             UUID        NOT NULL DEFAULT gen_random_uuid(),
    session_id     UUID        NOT NULL,
    user_id        UUID        NOT NULL,
    family_id      UUID        NOT NULL,
    token_hash     VARCHAR(64) NOT NULL,
    rotated_at     TIMESTAMPTZ NULL,
    replaced_by_id UUID        NULL,
    expires_at     TIMESTAMPTZ NOT NULL,
    revoked_at     TIMESTAMPTZ NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_auth_refresh_token PRIMARY KEY (id),
    CONSTRAINT uq_auth_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_refresh_session_owner FOREIGN KEY (session_id, user_id)
        REFERENCES auth_session (id, user_id)
);

CREATE INDEX idx_auth_refresh_family
    ON auth_refresh_token (family_id, revoked_at);

CREATE INDEX idx_auth_refresh_session
    ON auth_refresh_token (session_id);

-- 5. AUTH_MFA_USED_OTP: chống phát lại OTP 6 chữ số một lần của quản trị viên (API-003)
CREATE TABLE auth_mfa_used_otp (
    id        UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id   UUID        NOT NULL,
    otp_hash  VARCHAR(64) NOT NULL,
    time_step BIGINT      NOT NULL,
    used_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_auth_mfa_used_otp PRIMARY KEY (id),
    CONSTRAINT fk_auth_mfa_used_otp_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_auth_mfa_otp_once UNIQUE (user_id, otp_hash, time_step)
);

-- 6. AUTH_EMAIL_OUTBOX: hàng đợi thư xác minh / đặt lại mật khẩu song ngữ VI/JA (T027, T032)
CREATE TABLE auth_email_outbox (
    id                UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id           UUID         NULL,
    recipient_email   VARCHAR(254) NOT NULL,
    locale            VARCHAR(5)   NOT NULL,
    template_type     VARCHAR(40)  NOT NULL,
    subject           VARCHAR(200) NOT NULL,
    body_text         TEXT         NOT NULL,
    dev_token_preview TEXT         NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    sent_at           TIMESTAMPTZ  NULL,

    CONSTRAINT pk_auth_email_outbox PRIMARY KEY (id),
    CONSTRAINT fk_auth_email_outbox_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT chk_auth_outbox_locale CHECK (locale IN ('vi', 'ja')),
    CONSTRAINT chk_auth_outbox_type CHECK (template_type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    CONSTRAINT chk_auth_outbox_status CHECK (status IN ('PENDING', 'SENT_LOCAL', 'FAILED'))
);

CREATE INDEX idx_auth_email_outbox_recipient
    ON auth_email_outbox (recipient_email, created_at DESC);

-- 7. DATA_GRANT & DATA_GRANT_REVISION: cấp và rút quyền dùng dữ liệu AI (FR-DATA-001, API-008, AUX-003, AUX-030)
-- Mặc định KHÔNG có bản ghi = đóng quyền hoàn toàn (fail-closed, BR-006, BR-018)
CREATE TABLE data_grant (
    id             UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL,
    sources        JSONB        NOT NULL,
    purpose        VARCHAR(120) NOT NULL,
    provider       VARCHAR(120) NOT NULL,
    decision       VARCHAR(16)  NOT NULL,
    policy_version VARCHAR(64)  NOT NULL,
    revision       INTEGER      NOT NULL DEFAULT 1,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_data_grant PRIMARY KEY (id),
    CONSTRAINT fk_data_grant_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_data_grant_id_user UNIQUE (id, user_id),
    CONSTRAINT chk_data_grant_decision CHECK (decision IN ('GRANT', 'REVOKE')),
    CONSTRAINT chk_data_grant_revision CHECK (revision >= 1),
    CONSTRAINT chk_data_grant_purpose_not_blank CHECK (char_length(BTRIM(purpose)) > 0),
    CONSTRAINT chk_data_grant_provider_not_blank CHECK (char_length(BTRIM(provider)) > 0),
    CONSTRAINT chk_data_grant_policy_not_blank CHECK (char_length(BTRIM(policy_version)) > 0)
);

CREATE INDEX idx_data_grant_user_purpose
    ON data_grant (user_id, purpose, decision);

CREATE TABLE data_grant_revision (
    id             UUID         NOT NULL DEFAULT gen_random_uuid(),
    grant_id       UUID         NOT NULL,
    user_id        UUID         NOT NULL,
    revision       INTEGER      NOT NULL,
    sources        JSONB        NOT NULL,
    purpose        VARCHAR(120) NOT NULL,
    provider       VARCHAR(120) NOT NULL,
    decision       VARCHAR(16)  NOT NULL,
    policy_version VARCHAR(64)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_data_grant_revision PRIMARY KEY (id),
    CONSTRAINT uq_data_grant_rev UNIQUE (grant_id, revision),
    CONSTRAINT fk_data_grant_rev_owner FOREIGN KEY (grant_id, user_id)
        REFERENCES data_grant (id, user_id),
    CONSTRAINT chk_data_grant_rev_decision CHECK (decision IN ('GRANT', 'REVOKE'))
);

CREATE INDEX idx_data_grant_revision_user
    ON data_grant_revision (user_id, created_at DESC);
