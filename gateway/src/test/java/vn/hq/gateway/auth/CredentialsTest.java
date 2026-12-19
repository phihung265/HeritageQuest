package vn.hq.gateway.auth;

import com.nimbusds.jwt.SignedJWT;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CredentialsTest {
    @Test void passwordBoundaries() {
        assertFalse(Credentials.valid("123456789"));
        assertFalse(Credentials.valid(" ".repeat(12)));
        assertTrue(Credentials.valid("a".repeat(72)));
        assertFalse(Credentials.valid("đ".repeat(37)));
    }

    @Test void passwordStorage() throws Exception {
        Credentials c=new Credentials(UUID.randomUUID().toString());
        String hash=c.hash("Mật khẩu thử");
        assertTrue(c.matches("Mật khẩu thử",hash));
        assertFalse(c.matches("Mật khẩu khác",hash));
        assertNotEquals("Mật khẩu thử",hash);
    }

    @Test void sessionBoundAccess() throws Exception {
        Credentials c=new Credentials(UUID.randomUUID().toString());
        String refresh=c.randomToken();
        assertNotEquals(refresh,c.randomToken());
        assertEquals(32,Credentials.digest(refresh).length);
        var claims=SignedJWT.parse(c.access("user-1","TOURIST","sid-1")).getJWTClaimsSet();
        assertEquals("user-1",claims.getSubject());
        assertEquals("sid-1",claims.getStringClaim("sid"));
        assertEquals("TOURIST",claims.getStringClaim("role"));
        assertEquals(600000,claims.getExpirationTime().getTime()-claims.getIssueTime().getTime());
    }
}
