package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.AuthToken;
import com.ijca.modules.identity.domain.AuthTokenPurpose;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {

    Optional<AuthToken> findByTokenHashAndPurpose(String tokenHash, AuthTokenPurpose purpose);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthToken t
               SET t.consumedAt = :now
             WHERE t.id = :id
               AND t.consumedAt IS NULL
               AND t.expiresAt > :now
            """)
    int consumeAtomically(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE AuthToken t
               SET t.consumedAt = :now
             WHERE t.userId = :userId
               AND t.purpose = :purpose
               AND t.consumedAt IS NULL
            """)
    int invalidateActiveByUserAndPurpose(
            @Param("userId") UUID userId,
            @Param("purpose") AuthTokenPurpose purpose,
            @Param("now") Instant now
    );
}
