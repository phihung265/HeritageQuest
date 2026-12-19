package vn.hq.gateway.auth;

import com.github.benmanes.caffeine.cache.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Accounts {
    record Account(String userId, String email, String name, String role) {}
    record Session(String id, Account account) {}
    record Issued(Session session, String access, String refresh, Duration lifetime) {}
    record Login(String id, String hash) {}
    static class Failure extends RuntimeException {
        final int status;
        final String code;
        Failure(int status, String code, String message) {
            super(message); this.status=status; this.code=code;
        }
    }
    private final Cache<String,AtomicInteger> limits = Caffeine.newBuilder().maximumSize(20000)
            .expireAfterWrite(Duration.ofMinutes(1)).build();
    private final JdbcTemplate db;
    private final Credentials keys;

    Accounts(JdbcTemplate db, Credentials keys) { this.db=db; this.keys=keys; }

    void limit(String bucket, int count) {
        if (limits.get(bucket,k->new AtomicInteger()).incrementAndGet()>count)
            throw new Failure(429,"RATE_LIMITED","Quá nhiều yêu cầu. Vui lòng thử lại sau một phút.");
    }

    private static Failure expired() {
        return new Failure(401,"SESSION_ENDED","Phiên đã hết hạn hoặc đã thay đổi. Hãy tải lại trang.");
    }

    boolean active(String sid, String user, String role) {
        return db.queryForObject("""
                SELECT COUNT(*) FROM dbo.Sessions s JOIN dbo.Accounts a ON s.userId=a.userId
                WHERE s.sessionId=? AND s.userId=? AND a.role=? AND s.expiresAt>SYSUTCDATETIME()
                """, Integer.class,sid,user,role)==1;
    }

    private Account account(String uid) {
        return db.queryForObject("SELECT userId,email,displayName,role FROM dbo.Accounts WHERE userId=?",
                (rs,i)->new Account(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4)),uid);
    }

    private Session current(String cookie) {
        if (cookie==null || cookie.length()!=43) return null;
        return db.query("""
                SELECT sessionId,userId FROM dbo.Sessions WITH (UPDLOCK)
                WHERE refreshHash=? AND expiresAt>SYSUTCDATETIME()
                """, (rs,i)->new String[]{rs.getString(1),rs.getString(2)}, Credentials.digest(cookie))
                .stream().findFirst().map(row->new Session(row[0],account(row[1]))).orElse(null);
    }

    private Session require(String cookie, String sid) {
        Session s=current(cookie);
        if (s==null || !s.id.equals(sid)) throw expired();
        return s;
    }

    private void anonymous(String cookie) {
        if (current(cookie)!=null)
            throw new Failure(409,"SESSION_EXISTS","Bạn đang có phiên khác. Hãy tải lại trang trước khi tiếp tục.");
    }

    private Issued issue(String uid) {
        return rotate(new Session(UUID.randomUUID().toString(),account(uid)),true);
    }

    private Issued rotate(Session s, boolean fresh) {
        var a=s.account;
        var lifetime=Duration.ofDays(a.email==null?7:30);
        String raw=keys.randomToken();
        if (fresh) {
            db.update("DELETE TOP (100) FROM dbo.Sessions WHERE expiresAt<=SYSUTCDATETIME()");
            db.update("""
                    INSERT dbo.Sessions(sessionId,userId,refreshHash,expiresAt)
                    VALUES (?,?,?,DATEADD(day,?,SYSUTCDATETIME()))
                    """,s.id,a.userId,Credentials.digest(raw),(int)lifetime.toDays());
        } else if (db.update("""
                    UPDATE dbo.Sessions SET refreshHash=?,expiresAt=DATEADD(day,?,SYSUTCDATETIME())
                    WHERE sessionId=?
                    """,Credentials.digest(raw),(int)lifetime.toDays(),s.id)!=1) throw expired();
        return new Issued(s, keys.access(a.userId,a.role,s.id),raw,lifetime);
    }

    @Transactional
    public Issued guest(String cookie) {
        anonymous(cookie);
        String uid="guest-"+UUID.randomUUID();
        db.update("INSERT dbo.Accounts(userId,displayName) VALUES (?,?)",uid,"Khách");
        return issue(uid);
    }

    @Transactional
    public Issued register(String cookie,String sid,String email,String name,String password) {
        String uid;
        String hash=keys.hash(password);
        if (sid!=null) {
            Session guest=require(cookie,sid);
            uid=guest.account.userId;
            // Keep the exact identifier used by Tour, Check-in, Progress and Reward.
            if (guest.account.email!=null || db.update("""
                    UPDATE dbo.Accounts SET email=?,displayName=?,passwordHash=?
                    WHERE userId=? AND email IS NULL AND role='TOURIST'
                    """,email,name,hash,uid)!=1) throw expired();
            db.update("DELETE FROM dbo.Sessions WHERE userId=?",uid);
        } else {
            anonymous(cookie);
            uid="user-"+UUID.randomUUID();
            db.update("INSERT dbo.Accounts(userId,email,displayName,passwordHash) VALUES (?,?,?,?)",uid,email,name,hash);
        }
        return issue(uid);
    }

    @Transactional
    public Issued login(String cookie,String email,String password) {
        limit("email:"+email,10);
        anonymous(cookie);
        var login=db.query("SELECT userId,passwordHash FROM dbo.Accounts WITH (UPDLOCK) WHERE email=?",
                (rs,i)->new Login(rs.getString(1),rs.getString(2)),email).stream().findFirst().orElse(null);
        if (!keys.matches(password,login==null?null:login.hash))
            throw new Failure(401,"BAD_CREDENTIALS","Email hoặc mật khẩu không đúng.");
        return issue(login.id);
    }

    @Transactional
    public Issued refresh(String cookie,String expected) {
        Session s=current(cookie);
        if (expected!=null && (s==null || !expected.equals(s.id))) throw expired();
        return s==null ? null : rotate(s,false);
    }

    @Transactional
    public Issued profile(String cookie,String sid,String name) {
        Session s=require(cookie,sid);
        if (s.account.email==null) throw expired();
        db.update("UPDATE dbo.Accounts SET displayName=? WHERE userId=?",name,s.account.userId);
        return rotate(new Session(s.id,account(s.account.userId)),false);
    }

    @Transactional
    public Issued password(String cookie,String sid,String current,String replacement) {
        var s=require(cookie,sid);
        String uid=s.account.userId;
        limit("change:"+uid,8);
        String hash=db.queryForObject("SELECT passwordHash FROM dbo.Accounts WITH (UPDLOCK) WHERE userId=?",String.class,uid);
        if (!keys.matches(current,hash))
            throw new Failure(400,"WRONG_PASSWORD","Mật khẩu hiện tại không đúng.");
        if (current.equals(replacement))
            throw new Failure(400,"SAME_PASSWORD","Hãy chọn mật khẩu khác mật khẩu hiện tại.");
        db.update("UPDATE dbo.Accounts SET passwordHash=? WHERE userId=?",keys.hash(replacement),uid);
        db.update("DELETE FROM dbo.Sessions WHERE userId=?",uid);
        return issue(uid);
    }

    @Transactional
    public void logout(String cookie,String sid) {
        Session s=current(cookie);
        if (s==null) return;
        if (!s.id.equals(sid)) throw expired();
        db.update("DELETE FROM dbo.Sessions WHERE sessionId=?",sid);
    }
}
