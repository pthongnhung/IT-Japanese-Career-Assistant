package com.ijca.modules.career.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Danh mục mã vị trí ứng tuyển khởi tạo theo SRS Chương 4 (15 vị trí IT chính thức)
 * và tương thích 100% với dữ liệu mẫu T002 (BACKEND, FRONTEND).
 *
 * Quy ước mã: chữ in hoa ASCII, phân tách bằng dấu gạch dưới (_), khớp CHECK constraint PostgreSQL.
 */
public final class CareerRoleCatalog {

    public record RoleEntry(String code, String displayName, boolean active) {
    }

    private static final CareerRoleCatalog DEFAULT_CATALOG = of(List.of(
            new RoleEntry("BACKEND", "Backend Developer", true),
            new RoleEntry("FRONTEND", "Frontend Developer", true),
            new RoleEntry("FULLSTACK", "Full-stack Developer", true),
            new RoleEntry("MOBILE", "Mobile Developer", true),
            new RoleEntry("SOFTWARE_ENGINEER", "Software Engineer", true),
            new RoleEntry("QA_QC", "QA/QC", true),
            new RoleEntry("DEVOPS", "DevOps Engineer", true),
            new RoleEntry("CLOUD", "Cloud Engineer", true),
            new RoleEntry("DATA_ENGINEER", "Data Engineer", true),
            new RoleEntry("AI_ML", "AI/ML Engineer", true),
            new RoleEntry("BUSINESS_ANALYST", "Business Analyst", true),
            new RoleEntry("BRSE", "BrSE", true),
            new RoleEntry("IT_COMMUNICATOR", "IT Communicator", true),
            new RoleEntry("SYSTEM_ENGINEER", "System Engineer", true),
            new RoleEntry("PROJECT_MANAGER", "Project Manager", true)
    ));

    private final Map<String, RoleEntry> entriesByCode;

    private CareerRoleCatalog(Map<String, RoleEntry> entriesByCode) {
        this.entriesByCode = Collections.unmodifiableMap(entriesByCode);
    }

    public static CareerRoleCatalog defaultCatalog() {
        return DEFAULT_CATALOG;
    }

    public static CareerRoleCatalog of(List<RoleEntry> entries) {
        Map<String, RoleEntry> map = new LinkedHashMap<>();
        for (RoleEntry entry : entries) {
            String normalized = normalizeCode(entry.code());
            if (normalized == null) {
                throw new IllegalArgumentException("Role code must not be blank");
            }
            map.put(normalized, new RoleEntry(normalized, entry.displayName(), entry.active()));
        }
        return new CareerRoleCatalog(map);
    }

    public static String normalizeCode(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }

    public Optional<RoleEntry> findByCode(String rawCode) {
        String normalized = normalizeCode(rawCode);
        if (normalized == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entriesByCode.get(normalized));
    }

    public boolean isActiveRole(String rawCode) {
        return findByCode(rawCode).map(RoleEntry::active).orElse(false);
    }

    public Set<String> activeCodes() {
        Map<String, RoleEntry> active = new LinkedHashMap<>();
        for (Map.Entry<String, RoleEntry> entry : entriesByCode.entrySet()) {
            if (entry.getValue().active()) {
                active.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableSet(active.keySet());
    }
}
