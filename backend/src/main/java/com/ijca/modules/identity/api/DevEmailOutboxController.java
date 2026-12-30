package com.ijca.modules.identity.api;

import com.ijca.modules.identity.application.DevEmailOutboxService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint chỉ bật khi app.auth.dev-outbox-endpoint.enabled=true (tắt mặc định trong production),
 * phục vụ kiểm thử E2E trình duyệt luồng đăng ký -> xác minh email -> đặt lại mật khẩu không gửi mail thật.
 */
@RestController
@RequestMapping("/internal/dev/auth-outbox")
@ConditionalOnProperty(name = "app.auth.dev-outbox-endpoint.enabled", havingValue = "true")
public class DevEmailOutboxController {

    private final DevEmailOutboxService devEmailOutboxService;

    public DevEmailOutboxController(DevEmailOutboxService devEmailOutboxService) {
        this.devEmailOutboxService = devEmailOutboxService;
    }

    @GetMapping("/latest")
    public ResponseEntity<SessionIssueResult.DevOutboxTokenView> latest(
            @RequestParam("email") String email,
            @RequestParam(name = "type", defaultValue = "EMAIL_VERIFICATION") String type
    ) {
        return ResponseEntity.ok(devEmailOutboxService.findLatestByEmailAndType(email, type));
    }
}
