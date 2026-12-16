package com.ijca.modules.career.api;

/**
 * Cổng nạp dữ liệu mẫu idempotent cho module career (chỉ dùng trong local/test seeder).
 */
public interface CareerSeedPort {

    void ensureDemoCareerProfile(CareerSeedCommand command);
}
