package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Dữ liệu đầu vào nạp tài khoản & tùy chọn mẫu cho môi trường local/test.
 */
public record IdentitySeedCommand(
        UUID ownerId,
        String email,
        String uiLang,
        String taskLang,
        String feedbackLang,
        String zone
) {
}
