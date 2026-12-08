package vn.hq.gateway;

import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.*;
import reactor.core.publisher.Mono;

@Component
@Order(-2)
class GatewayErrors implements ErrorWebExceptionHandler {
    private final ObjectMapper mapper;
    GatewayErrors(ObjectMapper mapper) { this.mapper=mapper; }
    Mono<Void> write(ServerWebExchange ex,int status,String code,String message) {
        var response=ex.getResponse();
        response.setStatusCode(HttpStatusCode.valueOf(status));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        var error=Map.of("code",code,"message",message,"timestamp",Instant.now(),"details",List.of(),"path",ex.getRequest().getPath().value());
        try {
            var buffer=response.bufferFactory().wrap(mapper.writeValueAsBytes(Map.of("success",false,"error",error)));
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) { return Mono.error(e); }
    }
    public Mono<Void> handle(ServerWebExchange ex,Throwable e) {
        if (ex.getResponse().isCommitted()) return Mono.error(e);
        int status=e instanceof ResponseStatusException r ? r.getStatusCode().value() : 502;
        return write(ex,status,"GATEWAY_"+status,"Gateway không thể hoàn tất yêu cầu.");
    }
}
