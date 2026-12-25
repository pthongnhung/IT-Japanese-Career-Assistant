package com.ijca.modules.identity.application;

import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.identity.domain.IdempotencyRecord;
import com.ijca.modules.identity.infrastructure.IdempotencyRecordRepository;
import com.ijca.shared.api.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai chuẩn hóa dịch vụ Idempotency-Key (24 giờ, SRS Ch. 16) dựa trên bảng idempotency_record (Flyway V2).
 * Tham gia cùng transaction của service gọi (Propagation.MANDATORY/REQUIRED) để bảo đảm tính nguyên tử & rollback.
 */
@Service
public class IdempotencyService implements IdempotencyPort {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final IdempotencyRecordRepository idempotencyRecordRepository;

    public IdempotencyService(IdempotencyRecordRepository idempotencyRecordRepository) {
        this.idempotencyRecordRepository = idempotencyRecordRepository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public Optional<StoredIdempotencyResponse> findReplayOrRejectConflict(
            UUID ownerId,
            String operation,
            String idempotencyKey,
            String requestHash,
            Instant now
    ) {
        Optional<IdempotencyRecord> existingOpt = idempotencyRecordRepository
                .findByUserIdAndOperationAndIdempotencyKey(ownerId, operation, idempotencyKey);

        if (existingOpt.isEmpty()) {
            return Optional.empty();
        }

        IdempotencyRecord existing = existingOpt.get();
        if (!existing.isExpiredAt(now)) {
            if (!existing.getRequestHash().equals(requestHash)) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "IDEMPOTENCY_CONFLICT",
                        "idempotency.key.reused_with_different_payload",
                        List.of("Idempotency-Key"),
                        false
                );
            }
            return Optional.of(new StoredIdempotencyResponse(
                    existing.getResponseStatus(),
                    existing.getResponseEtag(),
                    existing.getResponseBody()
            ));
        }

        // Bản ghi đã hết hạn 24 giờ -> dọn sạch trước khi ghi bản mới
        idempotencyRecordRepository.delete(existing);
        idempotencyRecordRepository.flush();
        return Optional.empty();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void storeRecord(IdempotencyStoreCommand command) {
        IdempotencyRecord record = new IdempotencyRecord(
                UUID.randomUUID(),
                command.ownerId(),
                command.operation(),
                command.idempotencyKey(),
                command.requestHash(),
                command.responseStatus(),
                command.responseEtag(),
                command.responseBodyJson(),
                command.createdAt(),
                command.createdAt().plus(IDEMPOTENCY_TTL)
        );
        try {
            idempotencyRecordRepository.saveAndFlush(record);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "IDEMPOTENCY_CONFLICT",
                    "idempotency.key.concurrent_conflict",
                    List.of("Idempotency-Key"),
                    true
            );
        }
    }
}
