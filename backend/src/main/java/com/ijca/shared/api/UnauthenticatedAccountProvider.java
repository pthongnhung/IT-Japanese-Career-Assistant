package com.ijca.shared.api;

import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Triển khai mặc định an toàn trước khi có JWT Authentication (T029).
 * Luôn trả về Optional.empty() để ngăn truy cập công khai trái phép vào các API /api/v1/me/**.
 */
@Component
@ConditionalOnMissingBean(CurrentAccountProvider.class)
public class UnauthenticatedAccountProvider implements CurrentAccountProvider {

    @Override
    public Optional<UUID> getCurrentAccountId() {
        return Optional.empty();
    }
}
