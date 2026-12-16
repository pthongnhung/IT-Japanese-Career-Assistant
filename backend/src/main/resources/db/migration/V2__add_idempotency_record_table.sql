-- =============================================================================
-- V2: Bổ sung bảng idempotency_record phục vụ khóa chống trùng 24 giờ (SRS Ch. 16)
-- Phạm vi: T004A (API-010 PUT /api/v1/me/preferences) và tái sử dụng cho lệnh ghi sau này.
-- Lưu ý: Không chỉnh sửa V1 và không tạo lại các bảng đã tồn tại.
-- =============================================================================

CREATE TABLE idempotency_record (
    id              UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL,
    operation       VARCHAR(120) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    request_hash    VARCHAR(64)  NOT NULL,
    response_status INTEGER      NOT NULL,
    response_etag   VARCHAR(64)  NULL,
    response_body   JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at      TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_idempotency_record PRIMARY KEY (id),
    CONSTRAINT fk_idempotency_record_account FOREIGN KEY (user_id) REFERENCES account (id),
    CONSTRAINT uq_idempotency_user_op_key UNIQUE (user_id, operation, idempotency_key),
    CONSTRAINT chk_idempotency_operation_not_blank CHECK (char_length(BTRIM(operation)) > 0),
    CONSTRAINT chk_idempotency_key_length CHECK (
        char_length(BTRIM(idempotency_key)) BETWEEN 16 AND 128
    ),
    CONSTRAINT chk_idempotency_hash_sha256 CHECK (char_length(request_hash) = 64),
    CONSTRAINT chk_idempotency_status_valid CHECK (response_status BETWEEN 200 AND 599),
    CONSTRAINT chk_idempotency_expiry_after_created CHECK (expires_at > created_at)
);

CREATE INDEX idx_idempotency_record_expires_at
    ON idempotency_record (expires_at);
