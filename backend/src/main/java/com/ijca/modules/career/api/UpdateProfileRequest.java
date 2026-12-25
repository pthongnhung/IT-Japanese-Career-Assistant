package com.ijca.modules.career.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Request DTO khớp chính xác hợp đồng OpenAPI API-012 (PUT /api/v1/me/profile, additionalProperties: false).
 * Bắt giữ mọi trường lạ như ownerId/userId để tầng nghiệp vụ từ chối theo BR-004.
 */
@Schema(description = "Yêu cầu lưu phiên bản hồ sơ và danh sách ID mục đã được chủ hồ sơ xác nhận (FR-PRO-002)")
public final class UpdateProfileRequest {

    @Schema(description = "Danh sách các mục hồ sơ (0-100 phần tử)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final List<ProfileSectionInput> sections;

    @Schema(description = "Danh sách UUID của các mục được chủ hồ sơ xác nhận rõ ràng (0-100 phần tử)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final List<UUID> confirmedIds;

    @JsonIgnore
    @Schema(hidden = true)
    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public UpdateProfileRequest(
            @JsonProperty("sections") List<ProfileSectionInput> sections,
            @JsonProperty("confirmedIds") List<UUID> confirmedIds
    ) {
        this.sections = sections;
        this.confirmedIds = confirmedIds;
    }

    @JsonAnySetter
    void captureUnknownField(String key, Object val) {
        this.unknownFields.put(key, val);
    }

    public List<ProfileSectionInput> sections() {
        return sections;
    }

    public List<UUID> confirmedIds() {
        return confirmedIds;
    }

    @JsonIgnore
    @Schema(hidden = true)
    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
