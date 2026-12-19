package vn.hq.catalog.tour;

import vn.hq.catalog.Fault;
import vn.hq.catalog.ProgressClient;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Pattern;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import static vn.hq.catalog.Api.*;

@RestController
@Profile("tour")
public class TourController {
    private static final String BASE = "/api/v1/tours";
    private final JdbcTemplate db;
    private final ProgressClient progress;

    public TourController(JdbcTemplate db, ProgressClient progress) {
        this.db = db;
        this.progress = progress;
    }

    @GetMapping("/internal/v1/explore/tours")
    Object publishedStops() {
        return ok(db.queryForList("""
                SELECT t.tourId,t.name,q.poiId
                FROM dbo.Tours t JOIN dbo.Quests q ON q.tourId=t.tourId
                WHERE t.state='PUBLISHED' AND q.active=1
                ORDER BY CASE WHEN t.tourId LIKE 'tour-%' THEN 0 ELSE 1 END,t.tourId,q.questOrder
                """));
    }

    @GetMapping(BASE)
    Object list(HttpServletRequest request) {
        return ok(db.queryForList("""
                SELECT t.tourId,t.name,CAST(CASE WHEN p.userId IS NULL THEN 0 ELSE 1 END AS bit) AS joined
                FROM dbo.Tours t LEFT JOIN dbo.TourParticipants p ON t.tourId=p.tourId AND p.userId=?
                WHERE t.state='PUBLISHED' ORDER BY CASE WHEN t.tourId LIKE 'tour-%' THEN 0 ELSE 1 END,t.tourId
                """, user(request)));
    }

    public record Quest(String questId, String poiId, int questOrder, int expectedPoints, boolean active) {}

    private List<Quest> quests(String tour) {
        var items = db.query("""
                SELECT questId,poiId,questOrder,expectedPoints,active
                FROM dbo.Quests WHERE tourId=? AND EXISTS
                (SELECT 1 FROM dbo.Tours t WHERE t.tourId=Quests.tourId AND t.state='PUBLISHED')
                ORDER BY questOrder
                """, (rs,n) -> new Quest(rs.getString(1),rs.getString(2),rs.getInt(3),rs.getInt(4),rs.getBoolean(5)),tour);
        if (items.isEmpty()) throw new Fault(404,"NOT_FOUND","Không tìm thấy hành trình.");
        return items;
    }

    private boolean joined(String tour, String who) {
        return db.queryForObject("SELECT COUNT(*) FROM dbo.TourParticipants WHERE tourId=? AND userId=?",
                Integer.class,tour,who) > 0;
    }

    @GetMapping(BASE + "/mine")
    Object mine(HttpServletRequest request) {
        return ok(db.queryForList("""
                SELECT t.tourId,t.name,CAST(1 AS bit) AS joined,p.joinedAt
                FROM dbo.TourParticipants p JOIN dbo.Tours t ON t.tourId=p.tourId
                WHERE p.userId=? AND t.state='PUBLISHED' ORDER BY p.joinedAt DESC,t.tourId
                """, user(request)));
    }

    @GetMapping(BASE + "/{tour}/quests")
    Object activeQuests(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String tour) {
        user(request);
        return ok(quests(tour).stream().filter(Quest::active).toList());
    }

    @GetMapping("/internal/v1/tours/{tour}/quest-count")
    Object questCount(@PathVariable @Pattern(regexp=ID) String tour) {
        return ok(Map.of("tourId",tour,"totalQuests",quests(tour).stream().filter(Quest::active).count()));
    }

    @GetMapping("/internal/v1/tours/{tour}/participants/{userId}")
    Object participant(@PathVariable @Pattern(regexp=ID) String tour,
                       @PathVariable @Pattern(regexp="[A-Za-z0-9_-]{1,128}") String userId) {
        var rows = db.queryForList("""
                SELECT t.tourId, p.joinedAt FROM dbo.Tours t
                LEFT JOIN dbo.TourParticipants p ON p.tourId=t.tourId AND p.userId=?
                WHERE t.tourId=? AND t.state='PUBLISHED'
                """, userId, tour);
        if (rows.isEmpty()) throw new Fault(404,"NOT_FOUND","Không tìm thấy hành trình.");
        var participant = rows.getFirst();
        participant.put("userId", userId);
        participant.put("isParticipant", participant.get("joinedAt") != null);
        return ok(participant);
    }

    @GetMapping(BASE + "/{tour}")
    Object detail(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String tour) {
        String who = user(request);
        var items = quests(tour);
        boolean member = joined(tour,who);
        var completed = member ? progress.completed(who,tour) : Set.<String>of();
        int count = completed.size();
        return ok(Map.of("tourId",tour,"quests",items,"joined",member,"completed",completed,
                "progressPercent",Math.round(1000.0*count/items.size())/10.0,
                "status",count==0?"NOT_STARTED":count==items.size()?"COMPLETED":"IN_PROGRESS"));
    }

    @PostMapping(BASE + "/{tour}/join")
    Object join(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String tour) {
        String who = user(request);
        if ("ORGANIZER".equals(request.getHeader("X-User-Role")))
            throw new Fault(403,"FORBIDDEN","Hãy dùng tài khoản du khách để tham gia.");
        quests(tour);
        db.update("""
                INSERT dbo.TourParticipants(tourId,userId)
                SELECT ?,? WHERE NOT EXISTS (
                    SELECT 1 FROM dbo.TourParticipants WITH (UPDLOCK,HOLDLOCK) WHERE tourId=? AND userId=?
                )
                """,tour,who,tour,who);
        return ok(Map.of("tourId",tour,"joined",true));
    }

    @GetMapping("/internal/v1/tours/{tour}/quests/{quest}/verify")
    Object verify(@PathVariable @Pattern(regexp=ID) String tour,
                  @PathVariable @Pattern(regexp=ID) String quest,
                  @RequestParam @Pattern(regexp="[A-Za-z0-9_-]{1,128}") String userId) {
        var items = quests(tour);
        Quest target = items.stream().filter(q -> q.questId.equals(quest)).findFirst()
                .orElseThrow(() -> new Fault(404,"NOT_FOUND","Không tìm thấy nhiệm vụ trong hành trình."));
        if (!joined(tour,userId)) throw new Fault(403,"NOT_PARTICIPANT","Bạn chưa tham gia hành trình.");
        if (!target.active) throw new Fault(422,"INVALID_QUEST","Nhiệm vụ tạm ngừng.");
        checkOrder(items,target,progress.completedForVerification(userId,tour));
        return ok(Map.of("tourId",tour,"questId",quest,"poiId",target.poiId,"userId",userId,
                "isParticipant",true,"questOrder",target.questOrder,"isActive",true,"expectedPoints",target.expectedPoints));
    }

    public static void checkOrder(List<Quest> items, Quest target, Set<String> completed) {
        if (completed.contains(target.questId))
            throw new Fault(409,"QUEST_COMPLETED","Nhiệm vụ đã được hoàn thành.");
        for (Quest q : items)
            if (q.questOrder < target.questOrder && !completed.contains(q.questId))
                throw new Fault(422,"QUEST_OUT_OF_ORDER","Hãy hoàn thành nhiệm vụ trước và chờ đồng bộ.");
    }
}
