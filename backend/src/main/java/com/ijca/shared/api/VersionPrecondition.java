package com.ijca.shared.api;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/**
 * Tiện ích phân tích điều kiện phiên bản HTTP theo BR-030 và OpenAPI (If-Match / If-None-Match).
 * Dùng chung cho các lệnh ghi có phiên bản (API-010, API-011...) mà không tạo phụ thuộc chéo giữa các module.
 */
public record VersionPrecondition(boolean createOnly, Integer expectedRev) {

    private static final Pattern STRONG_ETAG_PATTERN = Pattern.compile("^\"v([1-9][0-9]*)\"$");

    public static String formatEtag(int revision) {
        return "\"v" + revision + "\"";
    }

    public static VersionPrecondition parse(
            String ifMatch,
            String ifNoneMatch,
            String preconditionRequiredMessageKey,
            String versionMismatchMessageKey
    ) {
        boolean hasIfMatch = ifMatch != null && !ifMatch.isBlank();
        boolean hasIfNoneMatch = ifNoneMatch != null && !ifNoneMatch.isBlank();

        if (hasIfMatch && hasIfNoneMatch) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_PRECONDITION_HEADERS",
                    "precondition.mutually_exclusive",
                    List.of("If-Match", "If-None-Match"),
                    false
            );
        }

        if (!hasIfMatch && !hasIfNoneMatch) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "PRECONDITION_REQUIRED",
                    preconditionRequiredMessageKey,
                    List.of("If-Match"),
                    false
            );
        }

        if (hasIfNoneMatch) {
            if (!"*".equals(ifNoneMatch.trim())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_IF_NONE_MATCH",
                        "precondition.if_none_match.wildcard_only",
                        List.of("If-None-Match"),
                        false
                );
            }
            return new VersionPrecondition(true, null);
        }

        Matcher matcher = STRONG_ETAG_PATTERN.matcher(ifMatch.trim());
        if (!matcher.matches()) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    versionMismatchMessageKey,
                    List.of("If-Match"),
                    false
            );
        }
        return new VersionPrecondition(false, Integer.parseInt(matcher.group(1)));
    }
}
