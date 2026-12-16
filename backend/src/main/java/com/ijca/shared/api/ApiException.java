package com.ijca.shared.api;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Ngoại lệ nghiệp vụ/HTTP chuẩn hóa giúp trả về application/problem+json
 * có mã lỗi ổn định, messageKey (I18N-01) và không rò rỉ stack trace nội bộ.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String messageKey;
    private final List<String> fields;
    private final boolean retryable;

    public ApiException(
            HttpStatus status,
            String code,
            String messageKey,
            List<String> fields,
            boolean retryable
    ) {
        super(code + ": " + messageKey);
        this.status = status;
        this.code = code;
        this.messageKey = messageKey;
        this.fields = fields == null ? List.of() : List.copyOf(fields);
        this.retryable = retryable;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public List<String> getFields() {
        return fields;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
