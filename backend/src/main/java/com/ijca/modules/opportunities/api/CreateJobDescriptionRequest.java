package com.ijca.modules.opportunities.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Request DTO khớp chính xác hợp đồng OpenAPI API-025 (POST /api/v1/job-descriptions, additionalProperties: false).
 * Chỉ nhận đúng 4 trường: text, sourceUrl (tùy chọn HTTPS), taskLang, feedbackLang.
 * Ghi nhận trường lạ (ví dụ ownerId) để từ chối theo BR-004 và OpenAPI schema.
 */
@Schema(description = "Yêu cầu lưu nguyên văn JD và khởi tạo tác vụ tách yêu cầu nháp (FR-JD-001 / API-025)")
public final class CreateJobDescriptionRequest {

    @Schema(description = "Nguyên văn nội dung JD do ứng viên dán (50–30.000 ký tự, giữ nguyên xuống dòng và khoảng trắng)", requiredMode = Schema.RequiredMode.REQUIRED)
    private final String text;

    @Schema(description = "Đường dẫn HTTPS tham chiếu gốc của tin tuyển dụng (tùy chọn, không tự truy cập)", example = "https://careers.example.com/jobs/backend-intern")
    private final String sourceUrl;

    @Schema(description = "Ngôn ngữ tác vụ", example = "ja", allowableValues = {"vi", "ja"}, requiredMode = Schema.RequiredMode.REQUIRED)
    private final String taskLang;

    @Schema(description = "Ngôn ngữ phản hồi cho danh sách yêu cầu trích xuất", example = "vi", allowableValues = {"vi", "ja"}, requiredMode = Schema.RequiredMode.REQUIRED)
    private final String feedbackLang;

    @JsonIgnore
    @Schema(hidden = true)
    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonCreator
    public CreateJobDescriptionRequest(
            @JsonProperty("text") String text,
            @JsonProperty("sourceUrl") String sourceUrl,
            @JsonProperty("taskLang") String taskLang,
            @JsonProperty("feedbackLang") String feedbackLang
    ) {
        this.text = text;
        this.sourceUrl = sourceUrl;
        this.taskLang = taskLang;
        this.feedbackLang = feedbackLang;
    }

    @JsonAnySetter
    void captureUnknownField(String key, Object val) {
        this.unknownFields.put(key, val);
    }

    public String text() {
        return text;
    }

    public String sourceUrl() {
        return sourceUrl;
    }

    public String taskLang() {
        return taskLang;
    }

    public String feedbackLang() {
        return feedbackLang;
    }

    @JsonIgnore
    @Schema(hidden = true)
    public Map<String, Object> unknownFields() {
        return Collections.unmodifiableMap(unknownFields);
    }
}
