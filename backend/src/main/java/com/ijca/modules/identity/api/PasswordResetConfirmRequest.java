package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Request body cho API-007 POST /api/v1/password-resets/confirm (additionalProperties: false).
 */
public class PasswordResetConfirmRequest {

    private String token;
    private String password;
    private final Set<String> unknownFields = new LinkedHashSet<>();

    @JsonAnySetter
    public void captureUnknownField(String name, Object ignored) {
        unknownFields.add(name);
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
