package vn.hq.auth;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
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

    private String session(HttpServletRequest request) {
        return request.getHeader("X-HQ-Session");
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
    ResponseEntity<?> guest(@CookieValue(value=COOKIE,required=false) String token) {
        accounts.limit("guest",100);
        return result(accounts.guest(token));
    }

    @PostMapping(ROOT+"register")
    ResponseEntity<?> register(@CookieValue(value=COOKIE,required=false) String token,
                               HttpServletRequest request,@Valid @RequestBody Registration form) {
        accounts.limit("register",40);
        return result(accounts.register(token,session(request),form.email.toLowerCase(Locale.ROOT),
                form.name.strip(),form.password));
    }

    @PostMapping(ROOT+"login")
    ResponseEntity<?> login(@CookieValue(value=COOKIE,required=false) String token,@Valid @RequestBody Login form) {
        accounts.limit("login",100);
        return result(accounts.login(token,form.email.toLowerCase(Locale.ROOT),form.password));
    }

    @PostMapping(ROOT+"refresh")
    ResponseEntity<?> refresh(@CookieValue(value=COOKIE,required=false) String token,HttpServletRequest request) {
        return result(accounts.refresh(token,session(request)));
    }

    @PostMapping(ROOT+"profile")
    ResponseEntity<?> profile(@CookieValue(value=COOKIE,required=false) String token,
                              HttpServletRequest request,@Valid @RequestBody Profile form) {
        return result(accounts.profile(token,session(request),form.name.strip()));
    }

    @PostMapping(ROOT+"password")
    ResponseEntity<?> change(@CookieValue(value=COOKIE,required=false) String token,
                             HttpServletRequest request,@Valid @RequestBody Password form) {
        return result(accounts.password(token,session(request),form.currentPassword,form.password));
    }

    @PostMapping(ROOT+"logout")
    ResponseEntity<?> logout(@CookieValue(value=COOKIE,required=false) String token,HttpServletRequest request) {
        accounts.logout(token,session(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,cookie("",Duration.ZERO))
                .body(Map.of("success",true,"data",Map.of("authenticated",false)));
    }

    @GetMapping("/internal/sessions/{id}")
    boolean active(@PathVariable String id,@RequestParam String user,@RequestParam String role) {
        return accounts.active(id,user,role);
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

    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentNotValidException.class})
    ResponseEntity<?> invalid() { return error(400,"INVALID_REQUEST","Hãy kiểm tra lại các thông tin đã nhập."); }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<?> unavailable() { return error(503,"AUTH_UNAVAILABLE","Không thể truy cập dữ liệu tài khoản."); }
}
