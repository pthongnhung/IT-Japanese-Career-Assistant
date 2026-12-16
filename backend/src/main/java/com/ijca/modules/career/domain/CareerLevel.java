package com.ijca.modules.career.domain;

import java.util.Locale;

public enum CareerLevel {
    INTERN,
    FRESHER,
    JUNIOR,
    MIDDLE,
    SENIOR;

    public static CareerLevel fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("CareerLevel must not be blank");
        }
        return CareerLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
