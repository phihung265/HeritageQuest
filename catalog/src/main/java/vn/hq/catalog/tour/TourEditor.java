package vn.hq.catalog.tour;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.hq.catalog.Fault;
import static vn.hq.catalog.Api.*;

@RestController
@Profile("tour")
@RequestMapping("/api/v1/tours/admin")
public class TourEditor {
    private final JdbcTemplate db;
    private final PublicationClient publications;

    public TourEditor(JdbcTemplate db, PublicationClient publications) {
        this.db=db;
        this.publications=publications;
    }

    public record Stop(@NotNull @Pattern(regexp=ID) String poiId,
                       @NotNull @Min(0) @Max(10000) Integer expectedPoints) {}
    public record Draft(@NotBlank @Size(max=120) String name,
                        @NotNull @Size(max=30) List<@NotNull @Valid Stop> quests,
                        @Positive Integer revision) {}

    private String editor(HttpServletRequest request) {
        String who=user(request);
        if (!"ADMIN".equals(request.getHeader("X-User-Role")) &&
                !"ORGANIZER".equals(request.getHeader("X-User-Role"))) throw forbidden();
        return who;
    }

    private Fault forbidden() {
        return new Fault(403,"FORBIDDEN","Bạn không được chỉnh sửa hành trình này.");
    }

    private Map<String,Object> locked(HttpServletRequest request,String id,int revision) {
        String who=editor(request);
        var row=db.queryForList("SELECT * FROM dbo.Tours WITH (UPDLOCK,HOLDLOCK) WHERE tourId=?",id)
                .stream().findFirst().orElseThrow(()->new Fault(404,"NOT_FOUND","Không tìm thấy hành trình."));
        if (!"ADMIN".equals(request.getHeader("X-User-Role")) && !who.equals(row.get("ownerId"))) throw forbidden();
        if (!Objects.equals(row.get("revision"),revision))
            throw new Fault(409,"STALE_REVISION","Hành trình đã thay đổi. Hãy tải lại.");
        if (!"DRAFT".equals(row.get("state")))
            throw new Fault(409,"TOUR_LOCKED","Chỉ có thể sửa bản nháp. Hãy tạo bản sao để giữ tiến độ cũ.");
        return row;
    }

    private List<Map<String,Object>> quests(String id) {
        return db.queryForList("""
                SELECT questId,poiId,questOrder,expectedPoints FROM dbo.Quests
                WHERE tourId=? ORDER BY questOrder
                """,id);
    }

    private Map<String,Object> full(Map<String,Object> row) {
        row.put("quests",quests((String)row.get("tourId")));
        return row;
    }

    @GetMapping
    public Object list(HttpServletRequest request) {
        String who=editor(request);
        var rows=db.queryForList("""
                SELECT * FROM dbo.Tours WHERE state<>'ARCHIVED' AND (ownerId=? OR ?='ADMIN')
                ORDER BY name,tourId
                """,who,request.getHeader("X-User-Role"));
        return ok(rows.stream().map(this::full).toList());
    }

    static void validateStops(List<Stop> stops) {
        var seen=new HashSet<String>();
        for (var stop:stops)
            if (!seen.add(stop.poiId())) throw new Fault(422,"DUPLICATE_POI","Mỗi điểm chỉ xuất hiện một lần.");
    }

    // The client edits a draft as one ordered list. Nothing can be joined before publication.
    private Object save(String id,Draft input) {
        validateStops(input.quests());
        db.update("DELETE FROM dbo.Quests WHERE tourId=?",id);
        int order=0;
        for (var stop:input.quests()) {
            db.update("INSERT dbo.Quests(questId,tourId,poiId,questOrder,expectedPoints) VALUES(?,?,?,?,?)",
                    "step-"+UUID.randomUUID(),id,stop.poiId(),++order,stop.expectedPoints());
        }
        return ok(full(db.queryForMap("SELECT * FROM dbo.Tours WHERE tourId=?",id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Object create(HttpServletRequest request,@Valid @RequestBody Draft input) {
        String who=editor(request);
        String id="trip-"+UUID.randomUUID();
        db.update("INSERT dbo.Tours(tourId,name,ownerId,state) VALUES(?,?,?,'DRAFT')",id,input.name().strip(),who);
        return save(id,input);
    }

    @PutMapping("/{id}")
    @Transactional
    public Object update(HttpServletRequest request,@PathVariable @Pattern(regexp=ID) String id,
                         @Valid @RequestBody Draft input) {
        if (input.revision()==null) throw new Fault(400,"INVALID_REQUEST","Thiếu phiên bản.");
        locked(request,id,input.revision());
        db.update("UPDATE dbo.Tours SET name=?,revision=revision+1 WHERE tourId=?",input.name().strip(),id);
        return save(id,input);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Object remove(HttpServletRequest request,@PathVariable @Pattern(regexp=ID) String id,
                         @RequestParam @Positive int revision) {
        locked(request,id,revision);
        db.update("UPDATE dbo.Tours SET state='ARCHIVED',revision=revision+1 WHERE tourId=?",id);
        return ok(Map.of("tourId",id,"state","ARCHIVED"));
    }

    @PostMapping("/{id}/publish")
    @Transactional
    public Object publish(HttpServletRequest request,@PathVariable @Pattern(regexp=ID) String id,
                          @RequestParam @Positive int revision) {
        var publication=publications.start(id,revision);
        locked(request,id,revision);
        var items=quests(id);
        if (items.isEmpty()) throw new Fault(422,"EMPTY_TOUR","Hãy thêm ít nhất một nhiệm vụ.");
        var stages=new ArrayList<PublicationClient.Stage>();
        var points=new HashMap<String,JsonNode>();
        for (var point:publication.points(user(request))) {
            if ("ACTIVE".equals(point.path("status").asText())) points.put(point.path("poiId").asText(),point);
        }
        for (var item:items) {
            var point=points.get(item.get("poiId"));
            if (point==null) throw new Fault(422,"POI_UNAVAILABLE","Điểm bị ẩn, tạm đóng hoặc không tồn tại.");
            stages.add(new PublicationClient.Stage((String)item.get("questId"),point.path("contentId").asText(null)));
        }
        publication.define(stages);
        db.update("UPDATE dbo.Tours SET state='PUBLISHED',revision=revision+1 WHERE tourId=?",id);
        return ok(full(db.queryForMap("SELECT * FROM dbo.Tours WHERE tourId=?",id)));
    }
}
