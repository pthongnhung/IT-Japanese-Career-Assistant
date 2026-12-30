package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Request body cho API-008 PUT /api/v1/me/grants/{id} (additionalProperties: false).
 */
public class UpsertDataGrantRequest {

    private List<String> sources;
    private String purpose;
    private String provider;
    private String decision;
    private String policyVersion;
    private final Set<String> unknownFields = new LinkedHashSet<>();

    @JsonAnySetter
    public void captureUnknownField(String name, Object ignored) {
        unknownFields.add(name);
    }

    public List<String> getSources() {
        return sources;
    }

    public void setSources(List<String> sources) {
        this.sources = sources;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getPolicyVersion() {
        return policyVersion;
    }

    public void setPolicyVersion(String policyVersion) {
        this.policyVersion = policyVersion;
    }

    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
