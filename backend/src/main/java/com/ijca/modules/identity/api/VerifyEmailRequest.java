package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Request body cho API-002 POST /api/v1/verifications (additionalProperties: false).
 */
public class VerifyEmailRequest {

    private String token;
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

    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
