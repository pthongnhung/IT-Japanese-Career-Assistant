package com.ijca.modules.career.domain;

import java.util.Locale;

public enum JapaneseLevel {
    NONE,
    N5,
    N4,
    N3,
    N2,
    N1;

    public static JapaneseLevel fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("JapaneseLevel must not be blank");
        }
        return JapaneseLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
