package com.ijca.modules.opportunities.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Request body chuẩn OpenAPI cho API-026 (POST /api/v1/job-descriptions/{id}/matches).
 * Chỉ chấp nhận đúng 3 trường: profileVersionId, targetId, requirements (0–100 mục theo schema Requirement).
 * Mọi trường thừa đều bị ghi nhận và từ chối bằng 422 VALIDATION_FAILED (additionalProperties: false).
 */
@Schema(description = "Yêu cầu đối chiếu năng lực với bộ yêu cầu JD đã duyệt (API-026)")
public final class CreateJdMatchRequest {

    @Schema(description = "ID phiên bản hồ sơ của cùng chủ sở hữu", requiredMode = Schema.RequiredMode.REQUIRED)
    private final UUID profileVersionId;

    @Schema(description = "ID mục tiêu ứng tuyển của cùng chủ sở hữu", requiredMode = Schema.RequiredMode.REQUIRED)
    private final UUID targetId;

    @Schema(description = "Danh sách yêu cầu JD đã duyệt (0–100 mục, schema Requirement)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final List<ReviewRequirementInput> requirements;

    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public CreateJdMatchRequest(
            @JsonProperty("profileVersionId") UUID profileVersionId,
            @JsonProperty("targetId") UUID targetId,
            @JsonProperty("requirements") List<ReviewRequirementInput> requirements
    ) {
        this.profileVersionId = profileVersionId;
        this.targetId = targetId;
        this.requirements = requirements;
    }

    @JsonAnySetter
    public void captureUnknownField(String name, Object value) {
        this.unknownFields.put(name, value);
    }

    public UUID profileVersionId() {
        return profileVersionId;
    }

    public UUID targetId() {
        return targetId;
    }

    public List<ReviewRequirementInput> requirements() {
        return requirements;
    }

    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
