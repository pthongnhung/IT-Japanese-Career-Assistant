package com.ijca.modules.career.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Một mục dữ kiện hồ sơ theo schema OpenAPI components.schemas.Fact (FR-PRO-002 / API-012).
 * Ghi nhận các khóa lạ (ví dụ ownerId/userId) để tầng nghiệp vụ từ chối theo BR-004 và additionalProperties: false.
 */
@Schema(description = "Dữ kiện hồ sơ gửi lên trong mảng sections của PUT /api/v1/me/profile")
public final class ProfileSectionInput {

    @Schema(description = "UUID nhận diện mục dữ kiện (tùy chọn khi tạo mới, dùng khớp với confirmedIds)")
    private final UUID id;

    @Schema(description = "Loại mục hồ sơ (PROJECT, CERTIFICATION, WORK_EXPERIENCE, EDUCATION, SKILL, TECHNOLOGY, CONTACT, GITHUB, PORTFOLIO, SUMMARY)", example = "PROJECT", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String field;

    @Schema(description = "Nội dung mục hồ sơ (chuỗi JSON có cấu trúc cho PROJECT/CERTIFICATION/WORK_EXPERIENCE/EDUCATION hoặc chuỗi văn bản cho mục đơn)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String value;

    @Schema(description = "Vị trí nguồn gốc dữ kiện (mặc định manual; ví dụ manual, project:booking-api, github:repo)", example = "manual")
    private final String locator;

    @Schema(description = "Trạng thái xác nhận bởi chủ hồ sơ (mặc định false nếu không nằm trong confirmedIds)")
    private final Boolean confirmed;

    @JsonIgnore
    @Schema(hidden = true)
    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public ProfileSectionInput(
            @JsonProperty("id") UUID id,
            @JsonProperty("field") String field,
            @JsonProperty("value") String value,
            @JsonProperty("locator") String locator,
            @JsonProperty("confirmed") Boolean confirmed
    ) {
        this.id = id;
        this.field = field;
        this.value = value;
        this.locator = locator;
        this.confirmed = confirmed;
    }

    @JsonAnySetter
    void captureUnknownField(String key, Object val) {
        this.unknownFields.put(key, val);
    }

    public UUID id() {
        return id;
    }

    public String field() {
        return field;
    }

    public String value() {
        return value;
    }

    public String locator() {
        return locator;
    }

    public Boolean confirmed() {
        return confirmed;
    }

    @JsonIgnore
    @Schema(hidden = true)
    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
