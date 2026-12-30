package com.ijca.modules.identity.api;

import com.ijca.modules.identity.application.DataGrantService;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho quản lý quyền dùng dữ liệu AI (FR-DATA-001; API-008, AUX-003, AUX-030).
 */
@RestController
@RequestMapping("/api/v1/me/grants")
@Tag(name = "DATA", description = "Cấp, xem lịch sử và rút quyền dùng dữ liệu cho AI (FR-DATA-001)")
@ConditionalOnProperty(name = "app.api.auth.enabled", havingValue = "true", matchIfMissing = true)
public class DataGrantController {

    private final DataGrantService dataGrantService;
    private final CurrentAccountProvider currentAccountProvider;

    public DataGrantController(
            DataGrantService dataGrantService,
            CurrentAccountProvider currentAccountProvider
    ) {
        this.dataGrantService = dataGrantService;
        this.currentAccountProvider = currentAccountProvider;
    }

    @GetMapping
    @Operation(operationId = "aux_003", summary = "Danh sách và lịch sử quyền dữ liệu của chính chủ")
    public ResponseEntity<DataGrantResponse.GrantListResponse> listGrants() {
        UUID ownerId = requireAuthenticatedAccountId();
        return ResponseEntity.ok(dataGrantService.listGrants(ownerId));
    }

    @PutMapping("/{id}")
    @Operation(operationId = "api_008", summary = "Cấp hoặc rút quyền dùng dữ liệu cho AI")
    public ResponseEntity<DataGrantResponse> upsertGrant(
            @PathVariable("id") UUID id,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) UpsertDataGrantRequest request
    ) {
        UUID ownerId = requireAuthenticatedAccountId();
        DataGrantResponse response = dataGrantService.upsertGrant(ownerId, id, request, idempotencyKey);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "aux_030", summary = "Rút toàn bộ quyền đã cấp trong bản ghi")
    public ResponseEntity<Void> revokeGrant(
            @PathVariable("id") UUID id,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        UUID ownerId = requireAuthenticatedAccountId();
        dataGrantService.revokeAllInGrant(ownerId, id, idempotencyKey);
        return ResponseEntity.noContent().build();
    }

    private UUID requireAuthenticatedAccountId() {
        return currentAccountProvider.getCurrentAccountId()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "auth.required",
                        List.of(),
                        false
                ));
    }
}
