package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.AuthEmailOutbox;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthEmailOutboxRepository extends JpaRepository<AuthEmailOutbox, UUID> {

    List<AuthEmailOutbox> findTop20ByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);

    Optional<AuthEmailOutbox> findFirstByRecipientEmailAndTemplateTypeOrderByCreatedAtDesc(
            String recipientEmail,
            String templateType
    );
}
