package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.Preference;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ thuộc module identity.
 * Luôn truy vấn theo userId (chủ sở hữu).
 */
public interface PreferenceRepository extends JpaRepository<Preference, UUID> {

    Optional<Preference> findByUserId(UUID userId);
}
