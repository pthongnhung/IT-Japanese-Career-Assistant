package com.ijca.modules.career.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Quy tắc kiểm tra dữ liệu nghiệp vụ cho mục tiêu ứng tuyển (FR-PRO-001, BR-005, OpenAPI API-011).
 *
 * - roleCode: bắt buộc, không rỗng/khoảng trắng, thuộc danh mục vị trí đang hoạt động (active = true).
 * - level: bắt buộc, đúng 1 trong 5 giá trị INTERN | FRESHER | JUNIOR | MIDDLE | SENIOR.
 * - japaneseLevel: bắt buộc, đúng 1 trong 6 giá trị tự khai NONE | N5 | N4 | N3 | N2 | N1 (không suy diễn chứng chỉ JLPT).
 * - goal: bắt buộc, hỗ trợ UTF-8 tiếng Việt & tiếng Nhật, 5-500 ký tự sau khi cắt khoảng trắng đầu cuối.
 */
public final class CareerTargetValidationRules {

    public static final int GOAL_MIN_LENGTH = 5;
    public static final int GOAL_MAX_LENGTH = 500;

    private static final Set<String> ALLOWED_LEVELS = Set.of(
            "INTERN",
            "FRESHER",
            "JUNIOR",
            "MIDDLE",
            "SENIOR"
    );

    private static final Set<String> ALLOWED_JAPANESE_LEVELS = Set.of(
            "NONE",
            "N5",
            "N4",
            "N3",
            "N2",
            "N1"
    );

    private CareerTargetValidationRules() {
    }

    public static List<String> findInvalidFields(
            String roleCode,
            String level,
            String japaneseLevel,
            String goal
    ) {
        return findInvalidFields(roleCode, level, japaneseLevel, goal, CareerRoleCatalog.defaultCatalog());
    }

    public static List<String> findInvalidFields(
            String roleCode,
            String level,
            String japaneseLevel,
            String goal,
            CareerRoleCatalog catalog
    ) {
        List<String> invalid = new ArrayList<>();
        if (!isValidActiveRoleCode(roleCode, catalog)) {
            invalid.add("roleCode");
        }
        if (!isValidLevel(level)) {
            invalid.add("level");
        }
        if (!isValidJapaneseLevel(japaneseLevel)) {
            invalid.add("japaneseLevel");
        }
        if (!isValidGoal(goal)) {
            invalid.add("goal");
        }
        return invalid;
    }

    public static boolean isValidActiveRoleCode(String roleCode, CareerRoleCatalog catalog) {
        return roleCode != null && !roleCode.isBlank() && catalog.isActiveRole(roleCode);
    }

    public static boolean isValidLevel(String level) {
        return level != null && ALLOWED_LEVELS.contains(level);
    }

    public static boolean isValidJapaneseLevel(String japaneseLevel) {
        return japaneseLevel != null && ALLOWED_JAPANESE_LEVELS.contains(japaneseLevel);
    }

    public static boolean isValidGoal(String goal) {
        if (goal == null) {
            return false;
        }
        String trimmed = goal.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        int codePointLength = trimmed.codePointCount(0, trimmed.length());
        return codePointLength >= GOAL_MIN_LENGTH && codePointLength <= GOAL_MAX_LENGTH;
    }

    public static String normalizeGoal(String goal) {
        return goal == null ? null : goal.trim();
    }
}
