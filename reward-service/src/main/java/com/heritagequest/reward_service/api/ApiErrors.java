package com.heritagequest.reward_service.api;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.ErrorResponse;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    public record Detail(String field, String issue) {}
    public record ErrorBody(String code, String message, List<Detail> details, Instant timestamp, String path) {}
    public record ErrorEnvelope(boolean success, ErrorBody error) {}

    @ExceptionHandler(ApiProblem.class)
    ResponseEntity<ErrorEnvelope> problem(ApiProblem ex, HttpServletRequest request) {
        return render(ex.status(), ex.code(), ex.getMessage(), List.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorEnvelope> validation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        var details = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new Detail(error.getField(), error.getDefaultMessage())).toList();
        return render(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Please check the input fields.", details, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorEnvelope> invalid(Exception ex, HttpServletRequest request) {
        return render(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The request has an invalid format.", List.of(), request);
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<ErrorEnvelope> missing(Exception ex, HttpServletRequest request) {
        return render(HttpStatus.NOT_FOUND, "NOT_FOUND", "Endpoint not found.", List.of(), request);
    }

    @ExceptionHandler(ErrorResponseException.class)
    ResponseEntity<ErrorEnvelope> framework(ErrorResponseException ex, HttpServletRequest request) {
        return render(ex.getStatusCode(), "HTTP_" + ex.getStatusCode().value(),
                "The request could not be processed.", List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorEnvelope> unexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse httpError) {
            var status = httpError.getStatusCode();
            var message = ex instanceof HttpRequestMethodNotSupportedException ? "Unsupported HTTP method."
                    : ex instanceof HttpMediaTypeNotSupportedException ? "Unsupported request media type."
                    : "The HTTP request could not be processed.";
            return ResponseEntity.status(status).headers(httpError.getHeaders()).body(new ErrorEnvelope(false,
                    new ErrorBody("HTTP_" + status.value(), message, List.of(), Instant.now(), request.getRequestURI())));
        }
        log.error("Unexpected Reward Service error", ex);
        return render(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "The request could not be processed.",
                List.of(), request);
    }

    private ResponseEntity<ErrorEnvelope> render(org.springframework.http.HttpStatusCode status, String code,
            String message, List<Detail> details, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorEnvelope(false,
                new ErrorBody(code, message, details, Instant.now(), request.getRequestURI())));
    }
}
