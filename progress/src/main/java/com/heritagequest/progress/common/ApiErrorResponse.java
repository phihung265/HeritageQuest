package com.heritagequest.progress.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Envelope phản hồi lỗi — đúng API Contract v1.0 mục 3.2:
 * {@code {success: false, error: {code, message, details, timestamp, path}}}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorResponse {

    private boolean success = false;
    private ErrorBody error;

    public ApiErrorResponse() {
    }

    public ApiErrorResponse(ErrorBody error) {
        this.error = error;
    }

    public static ApiErrorResponse of(String code, String message, List<FieldIssue> details, String path) {
        return new ApiErrorResponse(new ErrorBody(code, message, details, Instant.now(), path));
    }

    public boolean isSuccess() {
        return success;
    }

    public ErrorBody getError() {
        return error;
    }

    public void setError(ErrorBody error) {
        this.error = error;
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ErrorBody {
        private String code;
        private String message;
        private List<FieldIssue> details;
        private Instant timestamp;
        private String path;

        public ErrorBody() {
        }

        public ErrorBody(String code, String message, List<FieldIssue> details, Instant timestamp, String path) {
            this.code = code;
            this.message = message;
            this.details = details;
            this.timestamp = timestamp;
            this.path = path;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public List<FieldIssue> getDetails() {
            return details;
        }

        public void setDetails(List<FieldIssue> details) {
            this.details = details;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }
    }

    /** Một lỗi chi tiết theo từng field (dùng cho lỗi validation). */
    public record FieldIssue(String field, String issue) {
    }
}
