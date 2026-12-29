package com.ijca.modules.documents.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Request body chuẩn OpenAPI cho API-019 (POST /api/v1/cvs).
 * Chỉ chấp nhận đúng 6 trường theo openapi.yaml (additionalProperties: false):
 * name, profileVersionId, templateId, taskLang, jdVersionId (tùy chọn), parentId (tùy chọn).
 * Mọi trường thừa (ví dụ ownerId) đều bị ghi nhận và trả 422 VALIDATION_FAILED.
 */
@Schema(description = "Yêu cầu tạo mới hoặc sao chép CV từ dữ kiện đã xác nhận (API-019)")
public final class CreateCvRequest {

    @Schema(description = "Tên CV (1–100 ký tự, không chỉ chứa khoảng trắng)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String name;

    @Schema(description = "ID phiên bản hồ sơ của chính chủ", requiredMode = Schema.RequiredMode.REQUIRED)
    private final UUID profileVersionId;

    @Schema(description = "ID mẫu CV trong danh mục", requiredMode = Schema.RequiredMode.REQUIRED)
    private final UUID templateId;

    @Schema(description = "Ngôn ngữ nội dung CV (vi hoặc ja)", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"vi", "ja"})
    private final String taskLang;

    @Schema(description = "ID phiên bản JD cùng chủ sở hữu (tùy chọn khi tạo CV theo cơ hội cụ thể)")
    private final UUID jdVersionId;

    @Schema(description = "ID phiên bản CV gốc cùng chủ sở hữu (tùy chọn khi sao chép sang CV độc lập mới)")
    private final UUID parentId;

    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public CreateCvRequest(
            @JsonProperty("name") String name,
            @JsonProperty("profileVersionId") UUID profileVersionId,
            @JsonProperty("templateId") UUID templateId,
            @JsonProperty("taskLang") String taskLang,
            @JsonProperty("jdVersionId") UUID jdVersionId,
            @JsonProperty("parentId") UUID parentId
    ) {
        this.name = name;
        this.profileVersionId = profileVersionId;
        this.templateId = templateId;
        this.taskLang = taskLang;
        this.jdVersionId = jdVersionId;
        this.parentId = parentId;
    }

    @JsonAnySetter
    public void captureUnknownField(String fieldName, Object value) {
        this.unknownFields.put(fieldName, value);
    }

    public String name() {
        return name;
    }

    public UUID profileVersionId() {
        return profileVersionId;
    }

    public UUID templateId() {
        return templateId;
    }

    public String taskLang() {
        return taskLang;
    }

    public UUID jdVersionId() {
        return jdVersionId;
    }

    public UUID parentId() {
        return parentId;
    }

    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
