package com.ijca.modules.identity.application;

import com.ijca.modules.identity.api.SessionIssueResult;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.shared.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dịch vụ đọc hộp thư outbox cục bộ phục vụ kiểm thử E2E/local khi app.auth.dev-outbox-endpoint.enabled=true.
 */
@Service
public class DevEmailOutboxService {

    private final AuthEmailOutboxRepository outboxRepository;

    public DevEmailOutboxService(AuthEmailOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Transactional(readOnly = true)
    public SessionIssueResult.DevOutboxTokenView findLatestByEmailAndType(String email, String templateType) {
        String normalizedEmail = Account.normalizeEmail(email);
        return outboxRepository
                .findFirstByRecipientEmailAndTemplateTypeOrderByCreatedAtDesc(normalizedEmail, templateType)
                .map(entry -> new SessionIssueResult.DevOutboxTokenView(
                        entry.getId(),
                        entry.getRecipientEmail(),
                        entry.getTemplateType(),
                        entry.getLocale(),
                        entry.getSubject(),
                        entry.getDevTokenPreview()
                ))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "OUTBOX_NOT_FOUND",
                        "auth.dev_outbox.not_found",
                        List.of("email"),
                        false
                ));
    }
}
