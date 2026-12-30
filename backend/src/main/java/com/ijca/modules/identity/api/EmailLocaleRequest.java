package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Request body cho AUX-001 POST /api/v1/verifications/resend và API-006 POST /api/v1/password-resets.
 */
public class EmailLocaleRequest {

    private String email;
    private String locale;
    private final Set<String> unknownFields = new LinkedHashSet<>();

    @JsonAnySetter
    public void captureUnknownField(String name, Object ignored) {
        unknownFields.add(name);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }

    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
