package com.ijca.shared.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint kỹ thuật dùng cho T001 để xác nhận:
 * 1) Frontend có thể gọi được Backend qua HTTP/CORS.
 * 2) Backend có thể mở kết nối thật và thực thi truy vấn trên PostgreSQL.
 *
 * Lưu ý: Đặt dưới /internal để không làm ảnh hưởng hợp đồng nghiệp vụ /api/v1.
 */
@RestController
@RequestMapping("/internal")
@Tag(
        name = "System Internal",
        description = "Endpoint kỹ thuật kiểm tra kết nối Backend và PostgreSQL (không thuộc hợp đồng nghiệp vụ /api/v1)."
)
public class SystemStatusController {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public SystemStatusController(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/system-check")
    @Operation(
            summary = "Kiểm tra trạng thái Backend và kết nối PostgreSQL",
            description = "Thực thi truy vấn SELECT 1 và đọc metadata từ PostgreSQL để xác nhận kết nối thực tế."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Backend hoạt động và kết nối PostgreSQL thành công"),
            @ApiResponse(responseCode = "503", description = "Backend hoạt động nhưng không kết nối được PostgreSQL")
    })
    public ResponseEntity<SystemStatusResponse> checkSystem() {
        DatabaseStatus dbStatus = probeDatabase();
        String overallStatus = dbStatus.connected() ? "UP" : "DEGRADED";

        SystemStatusResponse response = new SystemStatusResponse(
                "IT Japanese Career Assistant",
                "Modular Monolith (Spring Boot + PostgreSQL)",
                overallStatus,
                Instant.now(),
                dbStatus
        );

        HttpStatus httpStatus = dbStatus.connected() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(httpStatus).body(response);
    }

    private DatabaseStatus probeDatabase() {
        long startNanos = System.nanoTime();
        try (Connection connection = dataSource.getConnection()) {
            Integer probe = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (probe == null || probe != 1) {
                throw new IllegalStateException("Unexpected probe query result: " + probe);
            }

            DatabaseMetaData metaData = connection.getMetaData();
            String product = metaData.getDatabaseProductName();
            String version = metaData.getDatabaseProductVersion();
            String databaseName = connection.getCatalog();
            if (databaseName == null || databaseName.isBlank()) {
                databaseName = "unknown";
            }

            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new DatabaseStatus(
                    true,
                    product,
                    version,
                    databaseName,
                    latencyMs,
                    "Kết nối PostgreSQL và thực thi SELECT 1 thành công."
            );
        } catch (Exception ex) {
            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new DatabaseStatus(
                    false,
                    "PostgreSQL",
                    "N/A",
                    "N/A",
                    latencyMs,
                    "Không thể kết nối cơ sở dữ liệu (" + ex.getClass().getSimpleName() + ")."
            );
        }
    }
}
