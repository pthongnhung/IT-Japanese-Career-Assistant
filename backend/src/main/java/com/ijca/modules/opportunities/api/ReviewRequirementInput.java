package com.ijca.modules.opportunities.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Một dòng yêu cầu được người dùng xác nhận trong body AUX-013 (PUT /api/v1/job-descriptions/{id}/requirements).
 * Khớp chặt OpenAPI components.schemas.Requirement (additionalProperties: false):
 * chỉ gồm id (tùy chọn), category, text và quote. Mọi trường lạ (status, ownerId, startOffset,
 * endOffset, skillCode, draft...) sẽ bị ghi nhận và từ chối bằng 422 VALIDATION_FAILED.
 */
@Schema(description = "Yêu cầu đã xác nhận theo schema OpenAPI Requirement (AUX-013)")
public final class ReviewRequirementInput {

    @Schema(description = "ID dòng nguồn (tùy chọn; giữ lại khi xác nhận/chỉnh từ bản trước)")
    private final UUID id;

    @Schema(allowableValues = {"MUST", "PREFERRED", "UNCLEAR"}, requiredMode = Schema.RequiredMode.REQUIRED)
    private final String category;

    @Schema(description = "Nội dung tiêu chí yêu cầu sau khi rà soát", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String text;

    @Schema(description = "Câu trích nguyên văn trong JD gốc (rỗng chỉ hợp lệ cho mục UNCLEAR thiếu thông tin)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String quote;

    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public ReviewRequirementInput(
            @JsonProperty("id") UUID id,
            @JsonProperty("category") String category,
            @JsonProperty("text") String text,
            @JsonProperty("quote") String quote
    ) {
        this.id = id;
        this.category = category;
        this.text = text;
        this.quote = quote;
    }

    @JsonAnySetter
    public void captureUnknownField(String name, Object value) {
        this.unknownFields.put(name, value);
    }

    public UUID id() {
        return id;
    }

    public String category() {
        return category;
    }

    public String text() {
        return text;
    }

    public String quote() {
        return quote;
    }

    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
