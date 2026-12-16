package com.ijca.modules.identity.application;

import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.IdentitySeedCommand;
import com.ijca.modules.identity.api.IdentitySeedPort;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.Preference;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.PreferenceRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service nội bộ của module identity, triển khai các giao diện công khai
 * trong com.ijca.modules.identity.api.
 */
@Service
public class IdentityAccountQueryService implements IdentityAccountQuery, IdentitySeedPort {

    /**
     * Giá trị hash tạm khóa đăng nhập dành riêng cho dữ liệu demo (T002).
     * KHÔNG phải mật khẩu plaintext và không được sử dụng để đăng nhập thật.
     *
     * Ghi chú kỹ thuật cho T027 (Đăng ký) và T029 (Đăng nhập + Spring Security):
     * - T027 phải băm mật khẩu người dùng bằng Argon2id/BCrypt (ví dụ DelegatingPasswordEncoder).
     * - T029 bắt buộc từ chối mọi tài khoản có password_hash bắt đầu bằng "{disabled}" với HTTP 401
     *   (không cho đăng nhập trực tiếp bằng tài khoản demo nếu chưa đặt mật khẩu hợp lệ).
     */
    private static final String NON_LOGINABLE_DEMO_HASH_PREFIX = "{disabled}demo-seed-non-loginable:";

    private final AccountRepository accountRepository;
    private final PreferenceRepository preferenceRepository;

    public IdentityAccountQueryService(
            AccountRepository accountRepository,
            PreferenceRepository preferenceRepository
    ) {
        this.accountRepository = accountRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountIdentityView> findAccountIdentity(UUID ownerId) {
        if (ownerId == null) {
            return Optional.empty();
        }
        return accountRepository.findById(ownerId).map(account -> {
            Optional<Preference> pref = preferenceRepository.findByUserId(ownerId);
            return new AccountIdentityView(
                    account.getId(),
                    account.getEmailKey(),
                    account.getStatus(),
                    account.getVerifiedAt(),
                    pref.map(Preference::getUiLang).orElse(null),
                    pref.map(Preference::getTaskLang).orElse(null),
                    pref.map(Preference::getFeedbackLang).orElse(null),
                    pref.map(Preference::getZone).orElse(null),
                    pref.map(Preference::getRev).orElse(null)
            );
        });
    }

    @Override
    @Transactional
    public void ensureDemoIdentity(IdentitySeedCommand command) {
        Instant now = Instant.now();

        if (!accountRepository.existsById(command.ownerId())) {
            String normalizedEmail = Account.normalizeEmail(command.email());
            if (accountRepository.findByEmailKey(normalizedEmail).isEmpty()) {
                Account demoAccount = new Account(
                        command.ownerId(),
                        normalizedEmail,
                        NON_LOGINABLE_DEMO_HASH_PREFIX + command.ownerId(),
                        AccountStatus.ACTIVE,
                        now,
                        now
                );
                accountRepository.save(demoAccount);
            }
        }

        if (preferenceRepository.findByUserId(command.ownerId()).isEmpty()) {
            UUID preferenceId = UUID.nameUUIDFromBytes(
                    ("demo-preference:" + command.ownerId()).getBytes(StandardCharsets.UTF_8)
            );
            Preference preference = new Preference(
                    preferenceId,
                    command.ownerId(),
                    command.uiLang(),
                    command.taskLang(),
                    command.feedbackLang(),
                    command.zone(),
                    1,
                    now
            );
            preferenceRepository.save(preference);
        }
    }
}
