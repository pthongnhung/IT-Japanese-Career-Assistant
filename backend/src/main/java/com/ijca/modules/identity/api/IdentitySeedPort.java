package com.ijca.modules.identity.api;

/**
 * Cổng nạp dữ liệu mẫu idempotent cho module identity (chỉ dùng trong local/test seeder).
 */
public interface IdentitySeedPort {

    void ensureDemoIdentity(IdentitySeedCommand command);
}
