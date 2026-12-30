package com.ijca.shared.api;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Bộ xử lý ngoại lệ tập trung trả về chuẩn application/problem+json (SRS Chương 16).
 * Không trả nguyên văn lỗi thư viện/stack trace ra ngoài.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemResponse> handleApiException(ApiException ex) {
        ProblemResponse body = new ProblemResponse(
                ex.getCode(),
                ex.getMessageKey(),
                newTraceId(),
                ex.getFields().isEmpty() ? null : ex.getFields(),
                ex.isRetryable()
        );
        return ResponseEntity.status(ex.getStatus())
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemResponse> handleValidationException(MethodArgumentNotValidException ex) {
        List<String> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField())
                .distinct()
                .toList();
        ProblemResponse body = new ProblemResponse(
                "VALIDATION_FAILED",
                "request.validation.failed",
                newTraceId(),
                fields.isEmpty() ? null : fields,
                false
        );
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ProblemResponse> handleMissingHeader(MissingRequestHeaderException ex) {
        ProblemResponse body = new ProblemResponse(
                "MISSING_REQUIRED_HEADER",
                "request.header.missing",
                newTraceId(),
                List.of(ex.getHeaderName()),
                false
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemResponse> handleMalformedJson(HttpMessageNotReadableException ex) {
        ProblemResponse body = new ProblemResponse(
                "MALFORMED_REQUEST_BODY",
                "request.body.malformed",
                newTraceId(),
                null,
                false
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        ProblemResponse body = new ProblemResponse(
                "VERSION_CONFLICT",
                "resource.version.changed",
                newTraceId(),
                List.of("If-Match"),
                false
        );
        return ResponseEntity.status(HttpStatus.PRECONDITION_FAILED)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        ProblemResponse body = new ProblemResponse(
                "MISSING_REQUIRED_PARAMETER",
                "request.parameter.missing",
                newTraceId(),
                List.of(ex.getParameterName()),
                false
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String field = ex.getName() != null ? ex.getName() : "parameter";
        ProblemResponse body = new ProblemResponse(
                "INVALID_PARAMETER",
                "request.parameter.invalid",
                newTraceId(),
                List.of(field),
                false
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    private String newTraceId() {
        return "tr-" + UUID.randomUUID().toString().substring(0, 12);
    }
}
