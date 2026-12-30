package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Kết quả phát hành phiên (API-003, API-004) gồm body JSON và thông tin cookie HttpOnly.
 */
public record SessionIssueResult(
        SessionTokenResponse body,
        String rawRefreshToken,
        String rawCsrfToken,
        long refreshMaxAgeSeconds
) {
    public record RevokeSessionResult(boolean clearCookies) {
    }

    public record DevOutboxTokenView(
            UUID id,
            String recipientEmail,
            String templateType,
            String locale,
            String subject,
            String devTokenPreview
    ) {
    }
}
