package vn.hq.gateway.auth;

import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.*;

@RestController
class AuthController {
    static final String ROOT="/api/v1/auth/";
    static final String COOKIE="hq_session";
    private final Accounts accounts;
    private final boolean secure;

    AuthController(Accounts accounts,@Value("${COOKIE_SECURE:true}") boolean secure) {
        this.accounts=accounts; this.secure=secure;
    }

    record Login(@NotBlank @Email @Size(max=254) String email, @NotNull @Size(max=128) String password) {}
    record Registration(@NotBlank @Email @Size(max=254) String email, @NotNull @Size(max=128) String password,
                        @NotBlank @Size(max=80) String name) {}
    record Profile(@NotBlank @Size(max=80) String name) {}
    record Password(@NotNull @Size(max=128) String currentPassword, @NotNull @Size(max=128) String password) {}

    // Keep each JDBC transaction and BCrypt operation off the WebFlux event loop.
    private Mono<ResponseEntity<?>> execute(Callable<ResponseEntity<?>> operation) {
        return Mono.fromCallable(operation).subscribeOn(Schedulers.boundedElastic());
    }

    private String cookie(String raw, Duration lifetime) {
        return ResponseCookie.from(COOKIE,raw).path(ROOT).maxAge(lifetime)
                .httpOnly(true).secure(secure).sameSite("Strict").build().toString();
    }

    private ResponseEntity<?> result(Accounts.Issued issued) {
        var response=ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (issued==null) return response.body(Map.of("success",true,"data",Map.of("authenticated",false)));
        var session=issued.session();
        return response.header(HttpHeaders.SET_COOKIE,cookie(issued.refresh(),issued.lifetime()))
                .body(Map.of("success",true,"data",Map.of("authenticated",true,"account",session.account(),
                        "sessionId",session.id(),"accessToken",issued.access(),"expiresIn",600)));
    }

    @PostMapping(ROOT+"guest")
    Mono<ResponseEntity<?>> guest(@CookieValue(value=COOKIE,required=false) String token) {
        return execute(() -> {
            accounts.limit("guest",100);
            return result(accounts.guest(token));
        });
    }

    @PostMapping(ROOT+"register")
    Mono<ResponseEntity<?>> register(@CookieValue(value=COOKIE,required=false) String token,
                               @RequestHeader(value="X-HQ-Session",required=false) String sid,@Valid @RequestBody Registration form) {
        return execute(() -> {
            accounts.limit("register",40);
            return result(accounts.register(token,sid,form.email.toLowerCase(Locale.ROOT),
                    form.name.strip(),form.password));
        });
    }

    @PostMapping(ROOT+"login")
    Mono<ResponseEntity<?>> login(@CookieValue(value=COOKIE,required=false) String token,@Valid @RequestBody Login form) {
        return execute(() -> {
            accounts.limit("login",100);
            return result(accounts.login(token,form.email.toLowerCase(Locale.ROOT),form.password));
        });
    }

    @PostMapping(ROOT+"refresh")
    Mono<ResponseEntity<?>> refresh(@CookieValue(value=COOKIE,required=false) String token,@RequestHeader(value="X-HQ-Session",required=false) String sid) {
        return execute(() -> result(accounts.refresh(token,sid)));
    }

    @PostMapping(ROOT+"profile")
    Mono<ResponseEntity<?>> profile(@CookieValue(value=COOKIE,required=false) String token,
                              @RequestHeader(value="X-HQ-Session",required=false) String sid,@Valid @RequestBody Profile form) {
        return execute(() -> result(accounts.profile(token,sid,form.name.strip())));
    }

    @PostMapping(ROOT+"password")
    Mono<ResponseEntity<?>> change(@CookieValue(value=COOKIE,required=false) String token,
                             @RequestHeader(value="X-HQ-Session",required=false) String sid,@Valid @RequestBody Password form) {
        return execute(() -> result(accounts.password(token,sid,form.currentPassword,form.password)));
    }

    @PostMapping(ROOT+"logout")
    Mono<ResponseEntity<?>> logout(@CookieValue(value=COOKIE,required=false) String token,@RequestHeader(value="X-HQ-Session",required=false) String sid) {
        return execute(() -> {
            accounts.logout(token,sid);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.SET_COOKIE,cookie("",Duration.ZERO))
                    .body(Map.of("success",true,"data",Map.of("authenticated",false)));
        });
    }

    private ResponseEntity<?> error(int status,String code,String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(
                Map.of("success",false,"error",Map.of("code",code,"message",message)));
    }

    @ExceptionHandler(Accounts.Failure.class)
    ResponseEntity<?> handle(Accounts.Failure e) { return error(e.status,e.code,e.getMessage()); }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<?> duplicate() { return error(409,"EMAIL_EXISTS","Email này đã được đăng ký."); }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<?> password() { return error(400,"PASSWORD_POLICY","Mật khẩu cần ít nhất 10 ký tự và tối đa 72 byte."); }

    @ExceptionHandler(ServerWebInputException.class)
    ResponseEntity<?> invalid() { return error(400,"INVALID_REQUEST","Hãy kiểm tra lại các thông tin đã nhập."); }

    @ExceptionHandler({DataAccessException.class,CannotCreateTransactionException.class})
    ResponseEntity<?> unavailable() { return error(503,"AUTH_UNAVAILABLE","Không thể truy cập dữ liệu tài khoản."); }
}
