package com.ijca.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.AuthSessionValidationPort;
import com.ijca.shared.api.ProblemResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Bộ lọc xác thực AccessJWT theo chuẩn Bearer Token (NFR-SEC-002 / TC-132).
 * - Nếu request gửi header Authorization: BẮT BUỘC xác minh chữ ký, iss, aud, exp và phiên (sid) còn hiệu lực.
 *   Bất kỳ lỗi nào đều trả ngay 401 application/problem+json (fail-closed, không đi tiếp).
 * - Nếu không gửi header Authorization: giữ SecurityContext trống; các endpoint bảo vệ sẽ từ chối 401
 *   thông qua CurrentAccountProvider.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthSessionValidationPort sessionValidationPort;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            AuthSessionValidationPort sessionValidationPort,
            ObjectMapper objectMapper
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.sessionValidationPort = sessionValidationPort;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null) {
            filterChain.doFilter(request, response);
            return;
        }

        if (!authHeader.startsWith(BEARER_PREFIX)) {
            writeUnauthorized(response, "UNAUTHORIZED", "auth.token.invalid");
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        Optional<AuthenticatedAccountPrincipal> principalOpt =
                jwtTokenProvider.parseAndVerify(token, Instant.now());

        if (principalOpt.isEmpty()) {
            writeUnauthorized(response, "UNAUTHORIZED", "auth.token.invalid");
            return;
        }

        AuthenticatedAccountPrincipal principal = principalOpt.get();
        if (!sessionValidationPort.isSessionActive(principal.accountId(), principal.sessionId())) {
            writeUnauthorized(response, "SESSION_REVOKED", "auth.session.revoked");
            return;
        }

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + principal.role()))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void writeUnauthorized(HttpServletResponse response, String code, String messageKey) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ProblemResponse problem = new ProblemResponse(
                code,
                messageKey,
                "tr-" + UUID.randomUUID().toString().substring(0, 12),
                null,
                false
        );
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
