package vn.hq.checkin;

import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
class CheckinController {
    private final Verification service;
    CheckinController(Verification service) { this.service=service; }

    record Receipt(UUID checkInId,double distance,String poiId) {}
    record Result(boolean success,String message,java.time.Instant timestamp,Receipt data) {}

    @Operation(summary="Xác minh chặng theo vị trí GPS", responses={
            @ApiResponse(responseCode="201",description="Check-in mới hoặc phát lại kết quả cùng khóa",
                content=@Content(schema=@Schema(implementation=Result.class))),
            @ApiResponse(responseCode="400",description="Dữ liệu hoặc khóa không hợp lệ"),
            @ApiResponse(responseCode="403",description="Chưa tham gia hoặc sai vai trò"),
            @ApiResponse(responseCode="409",description="Khóa đã dùng cho dữ liệu khác hoặc đã hoàn thành"),
            @ApiResponse(responseCode="422",description="Sai thứ tự, điểm đóng hoặc GPS không đạt"),
            @ApiResponse(responseCode="503",description="Dịch vụ phụ thuộc chưa sẵn sàng")
    })
    @PostMapping(value=Verification.PATH, produces="application/json", consumes="application/json")
    ResponseEntity<String> verify(@RequestHeader("X-User-Id") @NotBlank @Size(max=128) String user,
           @RequestHeader("Idempotency-Key") @Pattern(regexp="(?i)[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}") String key,
           @RequestBody @Valid Visit visit) {
        var reply=service.verify(user,UUID.fromString(key),visit);
        return ResponseEntity.status(reply.status()).body(reply.json());
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> error(Exception e,HttpServletRequest request) {
        Fault fault;
        if (e instanceof Fault f) fault=f;
        else if (e instanceof org.springframework.http.converter.HttpMessageNotReadableException)
            fault=new Fault(400,"INVALID_REQUEST","Mẫu vị trí không hợp lệ.");
        else if (e instanceof org.springframework.web.ErrorResponse r)
            fault=new Fault(r.getStatusCode().value(),"INVALID_REQUEST","Yêu cầu không hợp lệ.");
        else {
            org.slf4j.LoggerFactory.getLogger(Errors.class).error("Verification failed",e);
            fault=new Fault(500,"INTERNAL_ERROR","Không xử lý được yêu cầu.");
        }
        return ResponseEntity.status(fault.status).body(fault.body(request.getRequestURI()));
    }
}
