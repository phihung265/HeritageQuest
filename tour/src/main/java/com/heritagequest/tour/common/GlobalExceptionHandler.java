package com.heritagequest.tour.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Bắt mọi ngoại lệ và trả về error envelope chuẩn (contract v1.0 mục 3.2).
 * Không bao giờ ném raw stack trace ra ngoài (nguyên tắc 5.3 của contract).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
        return ResponseEntity.status(ex.getHttpStatus())
                .body(ApiErrorResponse.of(ex.getCode(), ex.getMessage(), ex.getDetails(), request.getRequestURI()));
    }

    /** Lỗi validation trên @RequestBody (@Valid). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest request) {
        List<ApiErrorResponse.FieldIssue> details = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toIssue)
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of("VALIDATION_ERROR", "Dữ liệu đầu vào không hợp lệ.", details,
                        request.getRequestURI()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraint(ConstraintViolationException ex,
                                                             HttpServletRequest request) {
        List<ApiErrorResponse.FieldIssue> details = ex.getConstraintViolations().stream()
                .map(v -> new ApiErrorResponse.FieldIssue(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of("VALIDATION_ERROR", "Dữ liệu đầu vào không hợp lệ.", details,
                        request.getRequestURI()));
    }

    /** JSON body sai định dạng (ví dụ: verifiedAt không đúng ISO-8601). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiErrorResponse.of("INVALID_REQUEST", "Body JSON không đọc được hoặc sai định dạng.",
                        null, request.getRequestURI()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintConflict(DataIntegrityViolationException ex,
                                                                     HttpServletRequest request) {
        if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql
                && (sql.getErrorCode() == 2627 || sql.getErrorCode() == 2601)) {
            String message = String.valueOf(sql.getMessage()).contains("UQ_quest_tour_order")
                    ? "Thứ tự nhiệm vụ đã được dùng trong tour này."
                    : "Bản ghi đã tồn tại.";
            return handleBusiness(BusinessException.conflict(message), request);
        }
        return handleGeneric(ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error at {}", request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiErrorResponse.of("INTERNAL_ERROR", "Đã xảy ra lỗi hệ thống, vui lòng thử lại sau.",
                        null, request.getRequestURI()));
    }

    private ApiErrorResponse.FieldIssue toIssue(FieldError error) {
        String message = error.getDefaultMessage() == null ? "Giá trị không hợp lệ" : error.getDefaultMessage();
        return new ApiErrorResponse.FieldIssue(error.getField(), message);
    }
}
