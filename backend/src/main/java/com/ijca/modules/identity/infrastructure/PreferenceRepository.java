package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.Preference;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository nội bộ thuộc module identity.
 * Luôn truy vấn theo userId (chủ sở hữu).
 */
public interface PreferenceRepository extends JpaRepository<Preference, UUID> {

    Optional<Preference> findByUserId(UUID userId);

    /**
     * Cập nhật nguyên tử (atomic conditional update) theo cơ chế Optimistic Locking (BR-030).
     * Chỉ cập nhật khi rev hiện tại khớp expectedRev để tránh ghi đè khi có cập nhật đồng thời.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Preference p
            SET p.uiLang = :uiLang,
                p.taskLang = :taskLang,
                p.feedbackLang = :feedbackLang,
                p.zone = :zone,
                p.rev = p.rev + 1,
                p.updatedAt = :updatedAt
            WHERE p.userId = :userId
              AND p.rev = :expectedRev
            """)
    int updateIfRevisionMatches(
            @Param("userId") UUID userId,
            @Param("expectedRev") int expectedRev,
            @Param("uiLang") String uiLang,
            @Param("taskLang") String taskLang,
            @Param("feedbackLang") String feedbackLang,
            @Param("zone") String zone,
            @Param("updatedAt") Instant updatedAt
    );
}
