package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.AuthRefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthRefreshTokenRepository extends JpaRepository<AuthRefreshToken, UUID> {

    Optional<AuthRefreshToken> findByTokenHash(String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthRefreshToken r
               SET r.revokedAt = :now
             WHERE r.familyId = :familyId
               AND r.revokedAt IS NULL
            """)
    int revokeByFamilyId(@Param("familyId") UUID familyId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthRefreshToken r
               SET r.revokedAt = :now
             WHERE r.sessionId = :sessionId
               AND r.revokedAt IS NULL
            """)
    int revokeBySessionId(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthRefreshToken r
               SET r.revokedAt = :now
             WHERE r.userId = :userId
               AND r.revokedAt IS NULL
            """)
    int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
