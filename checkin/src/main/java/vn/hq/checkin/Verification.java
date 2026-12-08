package vn.hq.checkin;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
class Verification {
    record Reply(int status,String json) {}
    static final String PATH="/api/v1/checkin/verify";
    private final JdbcTemplate db;
    private final Partners partners;
    private final ObjectMapper mapper;
    private final double accuracy;
    private final long maxAge, future;

    Verification(JdbcTemplate db, Partners partners, ObjectMapper mapper,
                 @Value("${hq.max-accuracy:50}") double accuracy,
                 @Value("${hq.max-age:120}") long maxAge, @Value("${hq.future-skew:15}") long future) {
        this.db=db; this.partners=partners; this.mapper=mapper;
        this.accuracy=accuracy; this.maxAge=maxAge; this.future=future;
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static Reply replay(String fingerprint,String stored,int status,String body) {
        if (!fingerprint.equals(stored)) throw new Fault(409,"KEY_REUSED","Khóa đã dùng cho dữ liệu khác.");
        return new Reply(status,body);
    }
    @Transactional
    public Reply verify(String user, UUID key, Visit visit) {
        // Lock lives until commit and serializes requests across service replicas.
        Integer lock = db.queryForObject("""
                SET NOCOUNT ON;
                IF @@TRANCOUNT=0 BEGIN TRANSACTION;
                DECLARE @rc int;
                EXEC @rc=sys.sp_getapplock @Resource=?, @LockMode='Exclusive', @LockOwner='Transaction', @LockTimeout=5000;
                SELECT @rc;
                """,Integer.class,"hq-checkin-"+hash(user));
        if (lock==null || lock<0) throw new Fault(503,"BUSY","Hãy gửi lại cùng khóa yêu cầu.");
        String fingerprint=hash(json(visit));
        var previous=db.query("SELECT payloadHash,httpStatus,response FROM dbo.CheckInAttempts WHERE userId=? AND requestKey=?",
                (rs,n)->replay(fingerprint,rs.getString(1),rs.getInt(2),rs.getString(3)),user,key.toString());
        if (!previous.isEmpty()) return previous.getFirst();
        Reply reply;
        try {
            var quest=partners.quest(user,visit);
            Rules.verifyQuest(user,visit,quest);
            var poi=partners.poi(quest.poiId());
            Instant now=Instant.now();
            double distance=Rules.verifyLocation(visit,poi,now,accuracy,maxAge,future);
            int completed=db.queryForObject("SELECT COUNT(*) FROM dbo.CheckIns WHERE userId=? AND tourId=? AND questId=?",
                    Integer.class,user,visit.tourId(),visit.questId());
            Rules.requireIncomplete(completed>0);
            String checkInId=UUID.randomUUID().toString();
            db.update("""
                    INSERT dbo.CheckIns(checkInId,userId,tourId,questId,poiId,verifiedAt,earnedPoints)
                    VALUES(?,?,?,?,?,?,?)
                    """,checkInId,user,visit.tourId(),visit.questId(),poi.poiId(),Timestamp.from(now),quest.expectedPoints());
            reply=new Reply(201,json(Map.of("success",true,"message","Đã ghi nhận check-in.","timestamp",now,
                    "data",Map.of("checkInId",checkInId,"distance",distance,"poiId",poi.poiId()))));
        } catch (Fault fault) {
            if (fault.status>=500) throw fault;
            reply=new Reply(fault.status,json(fault.body(PATH)));
        }
        db.update("INSERT dbo.CheckInAttempts(userId,requestKey,payloadHash,httpStatus,response) VALUES(?,?,?,?,?)",
                user,key.toString(),fingerprint,reply.status(),reply.json());
        return reply;
    }
}
