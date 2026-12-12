package vn.hq.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo-login")
class DemoSession {
    static final String PATH = "/api/v1/demo/session";
    private final MACSigner signer;

    DemoSession(@Value("${JWT_SECRET}") String secret) throws JOSEException {
        signer = new MACSigner(secret.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(PATH)
    ResponseEntity<Map<String,String>> start() throws JOSEException {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder()
                .issuer("heritagequest").audience("heritagequest-api")
                .subject("guest-" + UUID.randomUUID()).claim("role", "TOURIST")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plus(1, ChronoUnit.HOURS)))
                .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(signer);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("accessToken", jwt.serialize()));
    }
}
