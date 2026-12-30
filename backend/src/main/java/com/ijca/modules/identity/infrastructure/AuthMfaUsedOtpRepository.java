package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.AuthMfaUsedOtp;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthMfaUsedOtpRepository extends JpaRepository<AuthMfaUsedOtp, UUID> {

    boolean existsByUserIdAndOtpHashAndTimeStep(UUID userId, String otpHash, long timeStep);
}
