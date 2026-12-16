package com.ijca.modules.identity.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Giao diện công khai (Module API) của module identity.
 * Các module nghiệp vụ khác (ví dụ career) chỉ được giao tiếp qua interface này.
 */
public interface IdentityAccountQuery {

    Optional<AccountIdentityView> findAccountIdentity(UUID ownerId);
}
