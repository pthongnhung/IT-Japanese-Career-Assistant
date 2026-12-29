package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * Phản hồi 201 Created của API-019 (POST /api/v1/cvs).
 * Đảm bảo có đủ hai trường bắt buộc cvId và versionId theo OpenAPI kèm metadata và nội dung đã xác nhận.
 */
@Schema(description = "Kết quả tạo mới hoặc sao chép CV độc lập (API-019)")
public record CreateCvResponse(
        @Schema(description = "ID CV độc lập mới tạo", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID cvId,
        @Schema(description = "ID phiên bản CV bất biến vừa tạo", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID versionId,
        @Schema(description = "Số phiên bản trong CV này (bắt đầu từ 1)")
        int rev,
        @Schema(description = "Tên CV đã lưu")
        String name,
        @Schema(description = "ID mẫu CV đã dùng")
        UUID templateId,
        @Schema(description = "Mã mẫu CV")
        String templateCode,
        @Schema(description = "Phiên bản mẫu CV")
        int templateVersion,
        @Schema(description = "Ngôn ngữ nội dung CV (vi hoặc ja)")
        String taskLang,
        @Schema(description = "ID phiên bản hồ sơ nguồn")
        UUID profileVersionId,
        @Schema(description = "Số phiên bản hồ sơ nguồn")
        int profileRev,
        @Schema(description = "ID phiên bản JD gắn kèm (nếu có)")
        UUID jdVersionId,
        @Schema(description = "Số phiên bản JD gắn kèm (nếu có)")
        Integer jdRev,
        @Schema(description = "ID phiên bản CV cha (khi sao chép từ CV sẵn có)")
        UUID parentId,
        @Schema(description = "ID CV gốc (khi sao chép sang CV mới độc lập)")
        UUID copiedFromCvId,
        @Schema(description = "Tổng số dữ kiện đã xác nhận được đưa vào CV")
        int confirmedFactCount,
        @Schema(description = "Số dữ kiện chưa xác nhận đã bị loại trừ theo BR-007")
        int excludedUnconfirmedCount,
        @Schema(description = "Số chứng chỉ chờ kết quả hoặc dự kiến đã bị loại trừ theo TC-024")
        int excludedPendingCertificationCount,
        @Schema(description = "Nội dung CV đã lắp ráp từ dữ kiện đã xác nhận")
        CvContentView content,
        @Schema(description = "Thời điểm tạo phiên bản (UTC)")
        Instant createdAt
) {
}
