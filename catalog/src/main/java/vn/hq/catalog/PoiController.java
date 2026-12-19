package vn.hq.catalog;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import static vn.hq.catalog.Api.*;

@RestController
@Profile("poi")
class PoiController {
    private static final String BASE = "/api/v1/pois";
    private final JdbcTemplate db;
    private final ProgressClient progress;

    PoiController(JdbcTemplate db, ProgressClient progress) {
        this.db = db;
        this.progress = progress;
    }

    record Draft(@NotNull @Pattern(regexp=ID) String poiId,
                 @NotBlank @Size(max=120) String name, @NotBlank @Size(max=1200) String description,
                 @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                 @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                 @NotNull @Min(1) @Max(5000) Integer geofenceRadius,
                 @NotNull @Pattern(regexp="ACTIVE|INACTIVE") String status,
                 @Size(max=3000) String story, @Positive Integer revision) {}

    private Map<String,Object> find(String id) {
        return db.queryForList("SELECT * FROM dbo.Pois WHERE poiId=?", id).stream().findFirst()
                .orElseThrow(() -> new Fault(404, "NOT_FOUND", "Không tìm thấy điểm tham quan."));
    }

    private boolean manages(HttpServletRequest request, Map<String,Object> row) {
        String role = request.getHeader("X-User-Role");
        return "ADMIN".equals(role) || ("ORGANIZER".equals(role) && user(request).equals(row.get("ownerId")));
    }

    private Map<String,Object> view(HttpServletRequest request, Map<String,Object> row) {
        if (!manages(request, row)) {
            row.remove("story");
            row.remove("ownerId");
        }
        return row;
    }

    @GetMapping(BASE)
    Object list(HttpServletRequest request, @RequestParam(defaultValue="") @Size(max=120) String q) {
        user(request);
        var rows = q.isBlank() ? db.queryForList("SELECT * FROM dbo.Pois ORDER BY poiId")
                : db.queryForList("SELECT * FROM dbo.Pois WHERE CHARINDEX(?, name)>0 ORDER BY poiId", q.strip());
        return ok(rows.stream().map(row -> view(request, row)).toList());
    }

    @GetMapping(BASE + "/{id}")
    Object detail(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id) {
        user(request);
        return ok(view(request, find(id)));
    }

    @GetMapping("/internal/v1/pois/{id}/geofence")
    Object geofence(@PathVariable @Pattern(regexp=ID) String id) {
        var row = find(id);
        if (!"ACTIVE".equals(row.get("status")))
            throw new Fault(422, "POI_INACTIVE", "Điểm tham quan đang tạm ngừng hoạt động.");
        row.keySet().retainAll(Set.of("poiId","name","latitude","longitude","geofenceRadius","status"));
        return ok(row);
    }

    @GetMapping(BASE + "/{id}/content")
    Object content(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id) {
        String who = user(request);
        var row = find(id);
        String key = (String) row.get("contentId");
        if (key == null || row.get("story") == null)
            throw new Fault(404, "NOT_FOUND", "Điểm này chưa có bài đọc.");
        if (!manages(request,row) && !progress.unlocked(who,key))
            throw new Fault(403, "CONTENT_LOCKED", "Hoàn thành nhiệm vụ để mở bài đọc.");
        return ok(Map.of("contentId",key,"story",row.get("story")));
    }

    @PostMapping(BASE)
    @ResponseStatus(HttpStatus.CREATED)
    Object create(HttpServletRequest request, @Valid @RequestBody Draft draft) {
        String who = user(request);
        if (!manages(request, Map.of("ownerId",who))) throw forbidden();
        if (draft.story() != null || draft.revision() != null)
            throw new Fault(400, "INVALID_REQUEST", "Chỉ thêm bài đọc khi có quy tắc mở khóa.");
        db.update("""
                INSERT dbo.Pois(poiId,ownerId,name,description,latitude,longitude,geofenceRadius,status)
                VALUES(?,?,?,?,?,?,?,?)
                """, draft.poiId(), who, draft.name().strip(), draft.description().strip(), draft.latitude(),
                draft.longitude(), draft.geofenceRadius(), draft.status());
        return ok(find(draft.poiId()));
    }

    @PutMapping(BASE + "/{id}")
    Object update(HttpServletRequest request, @PathVariable @Pattern(regexp=ID) String id,
                  @Valid @RequestBody Draft draft) {
        user(request);
        var row = find(id);
        if (!manages(request,row)) throw forbidden();
        if (!id.equals(draft.poiId()) || draft.revision() == null ||
                (draft.story() != null && (row.get("contentId") == null || draft.story().isBlank())))
            throw new Fault(400,"INVALID_REQUEST","Kiểm tra mã điểm, phiên bản và bài đọc.");
        int changed = db.update("""
                UPDATE dbo.Pois SET name=?, description=?, latitude=?, longitude=?, geofenceRadius=?,
                    status=?, story=COALESCE(?,story), revision=revision+1 WHERE poiId=? AND revision=?
                """, draft.name().strip(), draft.description().strip(), draft.latitude(), draft.longitude(),
                draft.geofenceRadius(), draft.status(), draft.story(), id, draft.revision());
        if (changed != 1) throw new Fault(409,"STALE_REVISION","Dữ liệu đã thay đổi. Hãy tải lại danh sách.");
        return ok(find(id));
    }

    private Fault forbidden() {
        return new Fault(403, "FORBIDDEN", "Bạn không có quyền quản lý điểm này.");
    }
}
