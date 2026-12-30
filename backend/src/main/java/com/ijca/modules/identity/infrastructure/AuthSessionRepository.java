package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.AuthSession;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    Optional<AuthSession> findByIdAndUserId(UUID id, UUID userId);

    List<AuthSession> findByUserIdOrderByLastActiveAtDesc(UUID userId);

    List<AuthSession> findByUserIdAndRevokedAtIsNullOrderByLastActiveAtDesc(UUID userId);

    boolean existsByIdAndUserIdAndRevokedAtIsNullAndAbsoluteExpiresAtAfter(
            UUID id,
            UUID userId,
            Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthSession s
               SET s.revokedAt = :now,
                   s.revokeReason = :reason
             WHERE s.familyId = :familyId
               AND s.revokedAt IS NULL
            """)
    int revokeFamily(@Param("familyId") UUID familyId, @Param("reason") String reason, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthSession s
               SET s.revokedAt = :now,
                   s.revokeReason = :reason
             WHERE s.userId = :userId
               AND s.revokedAt IS NULL
            """)
    int revokeAllForUser(@Param("userId") UUID userId, @Param("reason") String reason, @Param("now") Instant now);
}
