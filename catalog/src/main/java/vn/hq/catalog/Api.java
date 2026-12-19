package vn.hq.catalog;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class Api {
    public static final String ID = "[A-Za-z0-9_-]{1,64}";
    public static String user(HttpServletRequest request) {
        String user = request.getHeader("X-User-Id");
        if (user == null || !user.matches("[A-Za-z0-9_-]{1,128}"))
            throw new Fault(401, "UNAUTHORIZED", "Bạn cần đăng nhập.");
        return user;
    }

    public static Map<String,Object> ok(Object data) {
        return Map.of("success", true, "data", data, "message", "Thao tác thành công.", "timestamp", Instant.now());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> error(Exception ex, HttpServletRequest request) {
        Fault fault;
        if (ex instanceof Fault f) fault = f;
        else if (ex instanceof HttpMessageNotReadableException || ex instanceof MethodArgumentTypeMismatchException)
            fault = new Fault(400, "INVALID_REQUEST", "Dữ liệu gửi lên không hợp lệ.");
        else if (ex instanceof DuplicateKeyException)
            fault = new Fault(409, "DUPLICATE_ID", "Mã này đã được sử dụng.");
        else if (ex instanceof ErrorResponse err)
            fault = new Fault(err.getStatusCode().value(), "INVALID_REQUEST", "Dữ liệu gửi lên không hợp lệ.");
        else {
            org.slf4j.LoggerFactory.getLogger(Api.class).error("Catalog request failed", ex);
            fault = new Fault(500, "INTERNAL_ERROR", "Chưa xử lý được yêu cầu.");
        }
        return ResponseEntity.status(fault.status).body(Map.of("success", false, "error",
                Map.of("code", fault.code, "message", fault.getMessage(), "details", List.of(),
                        "timestamp", Instant.now(), "path", request.getRequestURI())));
    }
}
