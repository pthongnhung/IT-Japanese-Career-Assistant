package com.ijca.shared.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Cấp phát và xác minh nghiêm ngặt AccessJWT (HS256, exp = iat + 600s, iss, aud, sub, sid, role).
 * Kiểm tra chữ ký, thuật toán, issuer, audience, hạn dùng (không dung sai mở rộng) theo NFR-SEC-002 / TC-132.
 */
@Component
public class JwtTokenProvider {

    private final AuthProperties authProperties;
    private final byte[] secretBytes;

    public JwtTokenProvider(AuthProperties authProperties) {
        this.authProperties = authProperties;
        String secret = authProperties.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.auth.jwt.secret must be at least 32 UTF-8 bytes");
        }
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issueAccessToken(UUID accountId, UUID sessionId, String role, Instant now) {
        long ttlSeconds = authProperties.getJwt().getAccessTokenTtlSeconds();
        Instant expiresAt = now.plusSeconds(ttlSeconds);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(authProperties.getJwt().getIssuer())
                .audience(authProperties.getJwt().getAudience())
                .subject(accountId.toString())
                .claim("sid", sessionId.toString())
                .claim("role", role)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .build();

        try {
            SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            JWSSigner signer = new MACSigner(secretBytes);
            signedJWT.sign(signer);
            return signedJWT.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign AccessJWT", ex);
        }
    }

    public Optional<AuthenticatedAccountPrincipal> parseAndVerify(String rawToken, Instant now) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(rawToken);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            JWSVerifier verifier = new MACVerifier(secretBytes);
            if (!jwt.verify(verifier)) {
                return Optional.empty();
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (claims == null) {
                return Optional.empty();
            }
            if (!authProperties.getJwt().getIssuer().equals(claims.getIssuer())) {
                return Optional.empty();
            }
            List<String> audiences = claims.getAudience();
            if (audiences == null || !audiences.contains(authProperties.getJwt().getAudience())) {
                return Optional.empty();
            }
            Date expiration = claims.getExpirationTime();
            Date issuedAt = claims.getIssueTime();
            if (expiration == null || issuedAt == null) {
                return Optional.empty();
            }
            Instant expInstant = expiration.toInstant();
            if (!expInstant.isAfter(now)) {
                return Optional.empty();
            }
            // Reject tokens issued far in the future (> 60s skew)
            if (issuedAt.toInstant().isAfter(now.plusSeconds(60))) {
                return Optional.empty();
            }

            String sub = claims.getSubject();
            String sid = claims.getStringClaim("sid");
            String role = claims.getStringClaim("role");
            if (sub == null || sid == null || role == null || role.isBlank()) {
                return Optional.empty();
            }

            UUID accountId = UUID.fromString(sub);
            UUID sessionId = UUID.fromString(sid);
            return Optional.of(new AuthenticatedAccountPrincipal(accountId, sessionId, role));
        } catch (ParseException | JOSEException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long getAccessTokenTtlSeconds() {
        return authProperties.getJwt().getAccessTokenTtlSeconds();
    }
}
