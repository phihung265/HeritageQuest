package vn.hq.catalog.poi;

import vn.hq.catalog.Fault;
import vn.hq.catalog.ProgressClient;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import static vn.hq.catalog.Api.*;

@RestController
@Profile("poi")
public class PoiController {
    private static final String BASE = "/api/v1/pois";
    private final JdbcTemplate db;
    private final ProgressClient progress;

    public PoiController(JdbcTemplate db, ProgressClient progress) {
        this.db = db;
        this.progress = progress;
    }

    private static final String SELECT = """
            SELECT p.poiId,p.ownerId,p.name,p.description,p.latitude,p.longitude,p.geofenceRadius,
                p.status,p.revision,p.hidden,c.contentId,c.story,i.imageUrl FROM dbo.Pois p
            LEFT JOIN dbo.POIContents c ON p.poiId=c.poiId
            LEFT JOIN dbo.POIImages i ON p.poiId=i.poiId
            """;

    record Draft(@NotNull @Pattern(regexp=ID) String poiId,
                 @NotBlank @Size(max=120) String name, @NotBlank @Size(max=1200) String description,
                 @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                 @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                 @NotNull @Min(1) @Max(5000) Integer geofenceRadius,
                 @NotNull @Pattern(regexp="ACTIVE|INACTIVE") String status,
                 @Size(max=3000) String story,
                 @Size(max=1000) @Pattern(regexp="(?:https://[^\\s]+|/images/[a-z0-9-]+[.]jpg)?") String imageUrl,
                 Boolean hidden, @Positive Integer revision) {}

    private Map<String,Object> find(String id) {
        return db.queryForList(SELECT + " WHERE p.poiId=?", id).stream().findFirst()
                .orElseThrow(() -> new Fault(404, "NOT_FOUND", "Không tìm thấy điểm tham quan."));
    }

    private boolean manages(HttpServletRequest request, Map<String,Object> row) {
        String role = request.getHeader("X-User-Role");
        return "ADMIN".equals(role) || ("ORGANIZER".equals(role) && user(request).equals(row.get("ownerId")));
    }

    private Map<String,Object> view(HttpServletRequest request, Map<String,Object> row) {
        if (!manages(request, row)) {
            if (Boolean.TRUE.equals(row.get("hidden"))) throw new Fault(404,"NOT_FOUND","Điểm đã ẩn.");
            row.remove("story");
            row.remove("ownerId");
        }
        return row;
    }

    // Keep the anonymous projection independent of the editor and unlocked content.
    @GetMapping("/internal/v1/explore/places")
    Object places() {
        return ok(db.queryForList("""
                SELECT p.poiId,p.name,p.description,p.latitude,p.longitude,i.imageUrl
                FROM dbo.Pois p LEFT JOIN dbo.POIImages i ON i.poiId=p.poiId
                WHERE p.hidden=0 AND p.status='ACTIVE' ORDER BY p.poiId
                """));
    }

    @GetMapping(BASE)
    Object list(HttpServletRequest request, @RequestParam(defaultValue="") @Size(max=120) String q) {
        user(request);
        var rows = q.isBlank() ? db.queryForList(SELECT + " ORDER BY p.poiId")
                : db.queryForList(SELECT + " WHERE CHARINDEX(?, p.name)>0 ORDER BY p.poiId", q.strip());
        return ok(rows.stream().filter(row -> !Boolean.TRUE.equals(row.get("hidden")) || manages(request,row))
                .map(row -> view(request, row)).toList());
    }

    @GetMapping(BASE + "/{id}")
    Object detail(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id) {
        user(request);
        return ok(view(request, find(id)));
    }

    @GetMapping("/internal/v1/pois/{id}/geofence")
    Object geofence(@PathVariable @Pattern(regexp=ID) String id) {
        var row = find(id);
        if (Boolean.TRUE.equals(row.get("hidden")) || !"ACTIVE".equals(row.get("status")))
            throw new Fault(422, "POI_INACTIVE", "Điểm tham quan đang tạm ngừng hoạt động.");
        row.keySet().retainAll(Set.of("poiId","name","latitude","longitude","geofenceRadius","status"));
        return ok(row);
    }

    @GetMapping(BASE + "/{id}/content")
    Object content(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id) {
        String who = user(request);
        var row = find(id);
        if (Boolean.TRUE.equals(row.get("hidden")) && !manages(request,row))
            throw new Fault(404,"NOT_FOUND","Điểm đã ẩn.");
        String key = (String) row.get("contentId");
        if (key == null || row.get("story") == null)
            throw new Fault(404, "NOT_FOUND", "Điểm này chưa có bài đọc.");
        if (!manages(request,row) && !progress.unlocked(who,key))
            throw new Fault(403, "CONTENT_LOCKED", "Hoàn thành nhiệm vụ để mở bài đọc.");
        return ok(Map.of("contentId",key,"story",row.get("story")));
    }

    private void saveMedia(Draft draft) {
        String id = draft.poiId();
        if (draft.story() != null && !draft.story().isBlank()) {
            if (db.update("UPDATE dbo.POIContents SET story=? WHERE poiId=?",draft.story(),id)==0)
                db.update("INSERT dbo.POIContents(poiId,contentId,story) VALUES(?,?,?)",
                        id,"cnt-"+UUID.randomUUID(),draft.story());
        }
        if (draft.imageUrl()!=null) {
            db.update("DELETE FROM dbo.POIImages WHERE poiId=?",id);
            if (!draft.imageUrl().isEmpty())
                db.update("INSERT dbo.POIImages(poiId,imageUrl) VALUES(?,?)",id,draft.imageUrl());
        }
    }

    @Transactional
    @PostMapping(BASE)
    @ResponseStatus(HttpStatus.CREATED)
    Object create(HttpServletRequest request, @Valid @RequestBody Draft draft) {
        String who = user(request);
        if (!manages(request, Map.of("ownerId",who))) throw forbidden();
        if (draft.revision()!=null || Boolean.TRUE.equals(draft.hidden()))
            throw new Fault(400,"INVALID_REQUEST","Dữ liệu điểm mới không hợp lệ.");
        db.update("""
                INSERT dbo.Pois(poiId,ownerId,name,description,latitude,longitude,geofenceRadius,status)
                VALUES(?,?,?,?,?,?,?,?)
                """, draft.poiId(), who, draft.name().strip(), draft.description().strip(), draft.latitude(),
                draft.longitude(), draft.geofenceRadius(), draft.status());
        saveMedia(draft);
        return ok(find(draft.poiId()));
    }

    @Transactional
    @PutMapping(BASE + "/{id}")
    Object update(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id,
                  @Valid @RequestBody Draft draft) {
        user(request);
        var row = find(id);
        if (!manages(request,row)) throw forbidden();
        if (!id.equals(draft.poiId()) || draft.revision() == null ||
                (draft.story() != null && draft.story().isBlank() && row.get("contentId") != null))
            throw new Fault(400,"INVALID_REQUEST","Kiểm tra mã điểm, phiên bản và bài đọc.");
        int changed = db.update("""
                UPDATE dbo.Pois SET name=?, description=?, latitude=?, longitude=?, geofenceRadius=?,
                    status=?, hidden=COALESCE(?,hidden), revision=revision+1 WHERE poiId=? AND revision=?
                """, draft.name().strip(), draft.description().strip(), draft.latitude(), draft.longitude(),
                draft.geofenceRadius(), draft.status(), draft.hidden(), id, draft.revision());
        if (changed != 1) throw new Fault(409,"STALE_REVISION","Dữ liệu đã thay đổi. Hãy tải lại danh sách.");
        saveMedia(draft);
        return ok(find(id));
    }

    @DeleteMapping(BASE + "/{id}")
    Object hide(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id,
                @RequestParam @Positive int revision) {
        user(request);
        if (!manages(request,find(id))) throw forbidden();
        if (db.update("UPDATE dbo.Pois SET hidden=1, revision=revision+1 WHERE poiId=? AND revision=?",id,revision)!=1)
            throw new Fault(409,"STALE_REVISION","Điểm đã thay đổi.");
        return ok(Map.of("poiId",id,"hidden",true));
    }

    private Fault forbidden() {
        return new Fault(403, "FORBIDDEN", "Bạn không có quyền quản lý điểm này.");
    }
}
