package com.ijca.modules.identity.application;

import com.ijca.shared.api.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Bộ đệm chống trùng (Idempotency-Key 24h) cho các endpoint công khai chưa có chủ sở hữu tài khoản
 * (như POST /api/v1/accounts, /verifications, /password-resets), tránh lỗi FK user_id khi tài khoản chưa tồn tại.
 */
@Component
public class PublicIdempotencyCache {

    private static final Duration TTL = Duration.ofHours(24);
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public Optional<Entry> findOrRejectConflict(
            String operation,
            String idempotencyKey,
            String requestHash,
            Instant now
    ) {
        String key = operation + "|" + idempotencyKey;
        Entry existing = entries.get(key);
        if (existing == null) {
            return Optional.empty();
        }
        if (!existing.expiresAt().isAfter(now)) {
            entries.remove(key, existing);
            return Optional.empty();
        }
        if (!existing.requestHash().equals(requestHash)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "IDEMPOTENCY_CONFLICT",
                    "idempotency.key.reused_with_different_payload",
                    List.of("Idempotency-Key"),
                    false
            );
        }
        return Optional.of(existing);
    }

    public void store(
            String operation,
            String idempotencyKey,
            String requestHash,
            int status,
            String bodyJson,
            Instant now
    ) {
        String key = operation + "|" + idempotencyKey;
        entries.put(key, new Entry(requestHash, status, bodyJson, now.plus(TTL)));
    }

    public void reset() {
        entries.clear();
    }

    public record Entry(
            String requestHash,
            int status,
            String bodyJson,
            Instant expiresAt
    ) {
    }
}
