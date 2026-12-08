package vn.hq.checkin;

import java.time.Instant;
import java.util.*;

class Fault extends RuntimeException {
    final int status;
    final String code;
    final List<?> details;

    Fault(int status, String code, String message) { this(status,code,message,List.of()); }
    Fault(int status, String code, String message,List<?> details) {
        super(message);
        this.status=status;
        this.code=code;
        this.details=details;
    }
    Map<String,Object> body(String path) {
        return Map.of("success",false,"error",Map.of("code",code,"message",getMessage(),
                "details",details,"timestamp",Instant.now(),"path",path));
    }
}
