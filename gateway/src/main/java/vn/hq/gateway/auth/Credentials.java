package vn.hq.gateway.auth;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
final class Credentials {
    private final SecureRandom random = new SecureRandom();
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);
    private final String missing = bcrypt.encode(UUID.randomUUID().toString());
    private final MACSigner signer;

    Credentials(@Value("${JWT_SECRET}") String key) throws JOSEException {
        signer = new MACSigner(key.getBytes(StandardCharsets.UTF_8));
    }

    static boolean valid(String value) {
        return value != null && !value.isBlank() && value.codePointCount(0,value.length()) >= 10
                && value.getBytes(StandardCharsets.UTF_8).length <= 72 && value.indexOf(0) < 0;
    }

    String hash(String value) {
        if (!valid(value)) throw new IllegalArgumentException();
        return bcrypt.encode(value);
    }

    boolean matches(String value, String hash) {
        return valid(value) && bcrypt.matches(value, hash == null ? missing : hash) && hash != null;
    }

    String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    String access(String user, String role, String session) {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer("heritagequest").audience("heritagequest-api")
                .subject(user).claim("role",role).claim("sid",session).jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        try { jwt.sign(signer); } catch (JOSEException e) { throw new IllegalStateException(e); }
        return jwt.serialize();
    }
}
