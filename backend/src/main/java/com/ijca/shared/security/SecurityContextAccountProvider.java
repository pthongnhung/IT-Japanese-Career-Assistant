package com.ijca.shared.security;

import com.ijca.shared.api.CurrentAccountProvider;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Triển khai chuẩn đọc chủ sở hữu từ Spring SecurityContext (AccessJWT đã xác thực & phiên chưa bị thu hồi).
 * Fail-closed: nếu chưa xác thực luôn trả Optional.empty().
 * Không đặt @Primary để các test tích hợp cũ (T004–T010) dùng @Primary stub vẫn tương thích hoàn toàn.
 */
@Component
public class SecurityContextAccountProvider implements CurrentAccountProvider {

    @Override
    public Optional<UUID> getCurrentAccountId() {
        return getCurrentPrincipal().map(AuthenticatedAccountPrincipal::accountId);
    }

    public Optional<AuthenticatedAccountPrincipal> getCurrentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthenticatedAccountPrincipal accountPrincipal) {
            return Optional.of(accountPrincipal);
        }
        return Optional.empty();
    }
}
