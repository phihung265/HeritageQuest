package vn.hq.checkin;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ProgressDelivery {
    private final JdbcTemplate db;
    private final ProgressClient client;
    ProgressDelivery(JdbcTemplate db,ProgressClient client) { this.db=db; this.client=client; }

    @Scheduled(fixedDelayString="${hq.sync-delay-ms:2000}")
    void drain() {
        // Atomic claim with a lease. A crash after remote commit replays the same UUID.
        var rows=db.query("""
                ;WITH due AS (SELECT TOP (1) * FROM dbo.CheckIns WITH (UPDLOCK,READPAST,ROWLOCK)
                 WHERE syncState='PENDING' AND nextTry<=SYSUTCDATETIME() ORDER BY nextTry,checkInId)
                UPDATE due SET tries=tries+1,nextTry=DATEADD(second,30,SYSUTCDATETIME())
                OUTPUT inserted.checkInId,inserted.userId,inserted.tourId,inserted.questId,
                       inserted.poiId,inserted.verifiedAt,inserted.earnedPoints,inserted.tries;
                """,(rs,n)->new Delivery(Map.of("checkInId",rs.getString(1).toLowerCase(Locale.ROOT),"userId",rs.getString(2),
                    "tourId",rs.getString(3),"questId",rs.getString(4),"poiId",rs.getString(5),
                    "verifiedAt",rs.getTimestamp(6).toInstant(),"earnedPoints",rs.getInt(7)),rs.getInt(8)));
        for (var item:rows) {
            String state="SYNCED";
            try { client.send(item.event()); }
            catch (Fault f) { state=f.status>=500 && item.attempt()<6 ? "PENDING" : "REVIEW"; }
            int delay=1 << Math.min(6,item.attempt());
            db.update("""
                    UPDATE dbo.CheckIns SET syncState=?,nextTry=DATEADD(second,?,SYSUTCDATETIME())
                    WHERE checkInId=? AND tries=? AND syncState='PENDING'
                    """,state,delay,item.event().get("checkInId"),item.attempt());
        }
    }
    record Delivery(Map<String,Object> event,int attempt) {}
}
