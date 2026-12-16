package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.IdempotencyRecord;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ thuộc module identity để lưu và tra cứu khóa Idempotency-Key theo chủ sở hữu.
 */
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, UUID> {

    Optional<IdempotencyRecord> findByUserIdAndOperationAndIdempotencyKey(
            UUID userId,
            String operation,
            String idempotencyKey
    );
}
