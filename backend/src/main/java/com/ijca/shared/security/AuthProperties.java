package com.ijca.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình xác thực JWT, Refresh Cookie, CSRF, TTL token và giới hạn tần suất (Sprint S1).
 */
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    private final Jwt jwt = new Jwt();
    private final Refresh refresh = new Refresh();
    private final RateLimit rateLimit = new RateLimit();
    private final DevOutboxEndpoint devOutboxEndpoint = new DevOutboxEndpoint();
    private int verificationTokenTtlMinutes = 30;
    private int passwordResetTokenTtlMinutes = 15;

    public Jwt getJwt() {
        return jwt;
    }

    public Refresh getRefresh() {
        return refresh;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public DevOutboxEndpoint getDevOutboxEndpoint() {
        return devOutboxEndpoint;
    }

    public int getVerificationTokenTtlMinutes() {
        return verificationTokenTtlMinutes;
    }

    public void setVerificationTokenTtlMinutes(int verificationTokenTtlMinutes) {
        this.verificationTokenTtlMinutes = verificationTokenTtlMinutes;
    }

    public int getPasswordResetTokenTtlMinutes() {
        return passwordResetTokenTtlMinutes;
    }

    public void setPasswordResetTokenTtlMinutes(int passwordResetTokenTtlMinutes) {
        this.passwordResetTokenTtlMinutes = passwordResetTokenTtlMinutes;
    }

    public static class Jwt {
        private String secret = "ijca-dev-only-change-me-in-production-32bytes-minimum-key";
        private String issuer = "ijca-api";
        private String audience = "ijca-web";
        private long accessTokenTtlSeconds = 600;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getAudience() {
            return audience;
        }

        public void setAudience(String audience) {
            this.audience = audience;
        }

        public long getAccessTokenTtlSeconds() {
            return accessTokenTtlSeconds;
        }

        public void setAccessTokenTtlSeconds(long accessTokenTtlSeconds) {
            this.accessTokenTtlSeconds = accessTokenTtlSeconds;
        }
    }

    public static class Refresh {
        private String cookieName = "IJCA_REFRESH";
        private String csrfCookieName = "IJCA_CSRF";
        private boolean cookieSecure = true;
        private String cookieSameSite = "Strict";
        private int ttlDays = 30;

        public String getCookieName() {
            return cookieName;
        }

        public void setCookieName(String cookieName) {
            this.cookieName = cookieName;
        }

        public String getCsrfCookieName() {
            return csrfCookieName;
        }

        public void setCsrfCookieName(String csrfCookieName) {
            this.csrfCookieName = csrfCookieName;
        }

        public boolean isCookieSecure() {
            return cookieSecure;
        }

        public void setCookieSecure(boolean cookieSecure) {
            this.cookieSecure = cookieSecure;
        }

        public String getCookieSameSite() {
            return cookieSameSite;
        }

        public void setCookieSameSite(String cookieSameSite) {
            this.cookieSameSite = cookieSameSite;
        }

        public int getTtlDays() {
            return ttlDays;
        }

        public void setTtlDays(int ttlDays) {
            this.ttlDays = ttlDays;
        }
    }

    public static class RateLimit {
        private int resendMaxPer15m = 3;
        private int publicAuthMaxPer15m = 30;

        public int getResendMaxPer15m() {
            return resendMaxPer15m;
        }

        public void setResendMaxPer15m(int resendMaxPer15m) {
            this.resendMaxPer15m = resendMaxPer15m;
        }

        public int getPublicAuthMaxPer15m() {
            return publicAuthMaxPer15m;
        }

        public void setPublicAuthMaxPer15m(int publicAuthMaxPer15m) {
            this.publicAuthMaxPer15m = publicAuthMaxPer15m;
        }
    }

    public static class DevOutboxEndpoint {
        private boolean enabled = false;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }
}
