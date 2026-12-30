package com.ijca.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.modules.identity.domain.TotpVerifier;
import java.time.Instant;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/**
 * Kiểm thử đơn vị bộ xác minh TOTP RFC 6238 cho MFA tài khoản quản trị (T029).
 */
class TotpVerifierTest {

    private static final String TEST_SECRET_BASE32 = "JBSWY3DPEHPK3PXP";

    @Test
    void generatesSixDigitCodeAndVerifiesWithinPlusMinusOneStep() {
        Instant now = Instant.ofEpochSecond(1_760_000_000L);
        String currentCode = TotpVerifier.generateCode(TEST_SECRET_BASE32, now);
        String prevCode = TotpVerifier.generateCode(TEST_SECRET_BASE32, now.minusSeconds(30));
        String nextCode = TotpVerifier.generateCode(TEST_SECRET_BASE32, now.plusSeconds(30));
        String expiredCode = TotpVerifier.generateCode(TEST_SECRET_BASE32, now.minusSeconds(90));

        assertThat(currentCode).matches("^[0-9]{6}$");
        assertThat(TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, currentCode, now)).isPresent();
        assertThat(TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, prevCode, now)).isPresent();
        assertThat(TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, nextCode, now)).isPresent();
        assertThat(TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, expiredCode, now)).isEmpty();
    }

    @Test
    void rejectsInvalidOtpOrBlankSecret() {
        Instant now = Instant.now();
        OptionalLong emptyWrongLen = TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, "12345", now);
        OptionalLong emptyBlankSecret = TotpVerifier.verifyAndMatchStep("", "123456", now);
        OptionalLong emptyNullOtp = TotpVerifier.verifyAndMatchStep(TEST_SECRET_BASE32, null, now);

        assertThat(emptyWrongLen).isEmpty();
        assertThat(emptyBlankSecret).isEmpty();
        assertThat(emptyNullOtp).isEmpty();
    }
}
