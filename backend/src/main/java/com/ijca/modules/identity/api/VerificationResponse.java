package com.ijca.modules.identity.api;

/**
 * Phản hồi 200 cho API-002 POST /api/v1/verifications (state = "ACTIVE").
 */
public record VerificationResponse(String state) {
}
