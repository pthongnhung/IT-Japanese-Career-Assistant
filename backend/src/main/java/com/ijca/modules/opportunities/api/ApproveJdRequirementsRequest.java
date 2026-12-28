package com.ijca.modules.opportunities.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Request body chuẩn OpenAPI cho AUX-013 (PUT /api/v1/job-descriptions/{id}/requirements).
 * Chỉ chấp nhận đúng 1 trường: requirements (0–100 dòng). Từ chối mọi trường lạ (additionalProperties: false).
 */
@Schema(description = "Danh sách các yêu cầu đã xác nhận để chốt phiên bản JD mới (AUX-013)")
public final class ApproveJdRequirementsRequest {

    @Schema(description = "Danh sách yêu cầu đã xác nhận (0–100 mục)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final List<ReviewRequirementInput> requirements;

    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public ApproveJdRequirementsRequest(
            @JsonProperty("requirements") List<ReviewRequirementInput> requirements
    ) {
        this.requirements = requirements;
    }

    @JsonAnySetter
    public void captureUnknownField(String name, Object value) {
        this.unknownFields.put(name, value);
    }

    public List<ReviewRequirementInput> requirements() {
        return requirements;
    }

    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
