package com.ijca.modules.identity.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Giao diện công khai (Module API) cung cấp dịch vụ chống trùng 24 giờ (bảng idempotency_record)
 * cho các module nghiệp vụ khác (ví dụ career) mà không truy cập nội bộ Repository của identity.
 */
public interface IdempotencyPort {

    /**
     * Tra cứu bản ghi chống trùng còn hiệu lực (24 giờ) theo (ownerId, operation, idempotencyKey).
     * - Nếu tồn tại, còn hạn và khớp requestHash: trả về bản ghi đã lưu để phát lại.
     * - Nếu tồn tại, còn hạn nhưng khác requestHash: ném ApiException HTTP 409 IDEMPOTENCY_CONFLICT.
     * - Nếu tồn tại nhưng đã hết hạn 24 giờ: xóa bản cũ và trả Optional.empty().
     */
    Optional<StoredIdempotencyResponse> findReplayOrRejectConflict(
            UUID ownerId,
            String operation,
            String idempotencyKey,
            String requestHash,
            Instant now
    );

    /**
     * Lưu bản ghi chống trùng mới (TTL 24 giờ) trong cùng transaction hiện tại.
     */
    void storeRecord(IdempotencyStoreCommand command);
}
