package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.Account;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ thuộc module identity.
 * Các module khác (như career) KHÔNG được tiêm trực tiếp Repository này;
 * phải gọi qua giao diện công khai ở com.ijca.modules.identity.api.
 */
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByEmailKey(String emailKey);
}
