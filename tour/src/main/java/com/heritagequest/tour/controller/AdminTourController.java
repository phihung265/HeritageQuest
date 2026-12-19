package com.heritagequest.tour.controller;
import com.heritagequest.tour.common.*;
import com.heritagequest.tour.config.UserContext;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
/** Admin/Organizer quản lý tour & quest. Role lấy từ X-User-Role (Gateway inject).
 *  Bản demo độc lập chỉ lắng nghe trên localhost và mô phỏng hai header của Gateway. */
@RestController @RequestMapping("/api/v1/admin/tours")
@Tag(name="Admin — Tour & Quest",description="Tạo/sửa/xuất bản tour, quản lý nhiệm vụ, thứ tự, liên kết POI")
public class AdminTourController{
 private final TourService svc; private final IdempotencyService idemSvc;
 public AdminTourController(TourService s,IdempotencyService i){svc=s;idemSvc=i;}
 private void idem(String key,String endpoint){requireAdmin();idemSvc.claimOrConflict(key,endpoint);}
 private void requireAdmin(){String r=UserContext.currentRole();
  if(UserContext.currentUserId()==null) throw BusinessException.unauthorized("Thiếu thông tin người dùng.");
  if(!"ADMIN".equals(r)&&!"ORGANIZER".equals(r))
   throw BusinessException.forbidden("Chỉ ADMIN/ORGANIZER mới quản lý tour được.");}
 @Operation(summary="Tất cả tour (kể cả DRAFT)") @GetMapping
 public ApiResponse<List<TourDto>> list(){requireAdmin();return ApiResponse.ok(svc.listAll());}
 @Operation(summary="Tạo tour (DRAFT)") @PostMapping
 public ResponseEntity<ApiResponse<TourDto>> create(@Valid @RequestBody TourRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST /api/v1/admin/tours");
  return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(svc.createTour(r,UserContext.currentUserId()),"Đã tạo tour."));}
 @Operation(summary="Sửa tour") @PutMapping("/{tourId}")
 public ApiResponse<TourDto> update(@PathVariable String tourId,@Valid @RequestBody TourRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"PUT /api/v1/admin/tours/"+tourId);return ApiResponse.ok(svc.updateTour(tourId,r));}
 @Operation(summary="Xuất bản tour") @PostMapping("/{tourId}/publish")
 public ApiResponse<TourDto> publish(@PathVariable String tourId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST publish "+tourId);return ApiResponse.ok(svc.publish(tourId),"Đã xuất bản tour.");}
 @Operation(summary="Gỡ xuất bản (về DRAFT)") @PostMapping("/{tourId}/unpublish")
 public ApiResponse<TourDto> unpublish(@PathVariable String tourId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST unpublish "+tourId);return ApiResponse.ok(svc.unpublish(tourId));}
 @Operation(summary="Lưu trữ tour") @PostMapping("/{tourId}/archive")
 public ApiResponse<TourDto> archive(@PathVariable String tourId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST archive "+tourId);return ApiResponse.ok(svc.archive(tourId));}
 @Operation(summary="Xóa tour (chỉ khi chưa có người tham gia)") @DeleteMapping("/{tourId}")
 public ApiResponse<String> delete(@PathVariable String tourId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"DELETE tour "+tourId);svc.deleteTour(tourId);return ApiResponse.ok("deleted");}
 @Operation(summary="Nhiệm vụ của tour (mọi trạng thái)") @GetMapping("/{tourId}/quests")
 public ApiResponse<List<QuestDto>> quests(@PathVariable String tourId){requireAdmin();return ApiResponse.ok(svc.listQuests(tourId,false));}
 @Operation(summary="Tạo nhiệm vụ") @PostMapping("/{tourId}/quests")
 public ResponseEntity<ApiResponse<QuestDto>> createQuest(@PathVariable String tourId,@Valid @RequestBody QuestRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST quests "+tourId);
  return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(svc.createQuest(tourId,r),"Đã tạo nhiệm vụ."));}
 @Operation(summary="Sửa nhiệm vụ") @PutMapping("/{tourId}/quests/{questId}")
 public ApiResponse<QuestDto> updateQuest(@PathVariable String tourId,@PathVariable String questId,@Valid @RequestBody QuestRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"PUT quest "+questId);return ApiResponse.ok(svc.updateQuest(tourId,questId,r));}
 @Operation(summary="Xóa nhiệm vụ") @DeleteMapping("/{tourId}/quests/{questId}")
 public ApiResponse<String> deleteQuest(@PathVariable String tourId,@PathVariable String questId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"DELETE quest "+questId);svc.deleteQuest(tourId,questId);return ApiResponse.ok("deleted");}
 @Operation(summary="Sắp xếp thứ tự nhiệm vụ",description="Body {questIds:[...]} theo đúng thứ tự 1..n") @PutMapping("/{tourId}/quests/reorder")
 public ApiResponse<List<QuestDto>> reorder(@PathVariable String tourId,@Valid @RequestBody ReorderRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"PUT reorder "+tourId);return ApiResponse.ok(svc.reorder(tourId,r.questIds()));}
 @Operation(summary="Liên kết POI vào tour (chỉ lưu poiId)") @PostMapping("/{tourId}/pois")
 public ApiResponse<TourDto> linkPoi(@PathVariable String tourId,@Valid @RequestBody PoiLinkRequest r,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"POST pois "+tourId);return ApiResponse.ok(svc.linkPoi(tourId,r));}
 @Operation(summary="Bỏ liên kết POI") @DeleteMapping("/{tourId}/pois/{poiId}")
 public ApiResponse<TourDto> unlinkPoi(@PathVariable String tourId,@PathVariable String poiId,@RequestHeader(value="Idempotency-Key",required=false) String k){idem(k,"DELETE poi "+tourId+"/"+poiId);return ApiResponse.ok(svc.unlinkPoi(tourId,poiId));}
}
