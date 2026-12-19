package com.heritagequest.tour.common;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Ngoại lệ nghiệp vụ — luôn được {@link GlobalExceptionHandler} chuyển thành
 * error envelope đúng contract (mã lỗi + HTTP status theo bảng 3.3).
 */
public class BusinessException extends RuntimeException {

    private final String code;
    private final HttpStatus httpStatus;
    private final List<ApiErrorResponse.FieldIssue> details;

    public BusinessException(String code, HttpStatus httpStatus, String message) {
        this(code, httpStatus, message, null);
    }

    public BusinessException(String code, HttpStatus httpStatus, String message,
                             List<ApiErrorResponse.FieldIssue> details) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
        this.details = details;
    }

    public String getCode() {
        return code;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public List<ApiErrorResponse.FieldIssue> getDetails() {
        return details;
    }

    // ---- Factory methods cho các lỗi thường gặp (theo contract v1.0) ----

    public static BusinessException badRequest(String message) {
        return new BusinessException("BAD_REQUEST", HttpStatus.BAD_REQUEST, message);
    }

    public static BusinessException unauthorized(String message) {
        return new BusinessException("UNAUTHORIZED", HttpStatus.UNAUTHORIZED, message);
    }

    public static BusinessException forbidden(String m){return new BusinessException("FORBIDDEN",HttpStatus.FORBIDDEN,m);}
    public static BusinessException conflict(String m){return new BusinessException("CONFLICT",HttpStatus.CONFLICT,m);}
    public static BusinessException notFound(String message) {
        return new BusinessException("NOT_FOUND", HttpStatus.NOT_FOUND, message);
    }

    /** Quest đã hoàn thành trước đó — contract v1.0 quy định 409 CONFLICT. */
    public static BusinessException questAlreadyCompleted(String questId) {
        return new BusinessException("QUEST_ALREADY_COMPLETED", HttpStatus.CONFLICT,
                "Quest này đã được hoàn thành trước đó: " + questId);
    }

    public static BusinessException unprocessable(String message) {
        return new BusinessException("UNPROCESSABLE_ENTITY", HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
