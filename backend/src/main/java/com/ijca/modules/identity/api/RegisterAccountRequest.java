package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Request body cho API-001 POST /api/v1/accounts (additionalProperties: false).
 */
public class RegisterAccountRequest {

    private String email;
    private String password;
    private String locale;
    private String termsVersion;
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

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public void setTermsVersion(String termsVersion) {
        this.termsVersion = termsVersion;
    }

    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
