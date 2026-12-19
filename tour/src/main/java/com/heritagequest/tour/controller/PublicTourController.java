package com.heritagequest.tour.controller;
import com.heritagequest.tour.common.ApiResponse;
import com.heritagequest.tour.config.UserContext;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.service.*;
import com.heritagequest.tour.common.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/tours")
@Tag(name="Tourist — Tour",description="Danh sách/chi tiết tour đã xuất bản, nhiệm vụ, tham gia tour")
public class PublicTourController{
 private final TourService svc; private final IdempotencyService idem;
 public PublicTourController(TourService s,IdempotencyService i){svc=s;idem=i;}
 @Operation(summary="Danh sách tour đã xuất bản") @GetMapping
 public ApiResponse<List<TourDto>> list(){return ApiResponse.ok(svc.listPublished());}
 @Operation(summary="Chi tiết tour") @GetMapping("/{tourId}")
 public ApiResponse<TourDto> detail(@PathVariable String tourId){return ApiResponse.ok(svc.getTour(tourId,true));}
 @Operation(summary="Danh sách nhiệm vụ của tour (theo thứ tự)") @GetMapping("/{tourId}/quests")
 public ApiResponse<List<QuestDto>> quests(@PathVariable String tourId){svc.getTour(tourId,true);return ApiResponse.ok(svc.listQuests(tourId,true));}
 @Operation(summary="Tham gia tour (cần X-User-Id từ Gateway)") @PostMapping("/{tourId}/join")
 public ResponseEntity<ApiResponse<ParticipantDto>> join(@PathVariable String tourId,
   @RequestHeader(value="Idempotency-Key",required=false) String idempotencyKey){
  if(UserContext.currentUserId()==null)throw BusinessException.unauthorized("Thiếu thông tin người dùng.");
  if("ORGANIZER".equals(UserContext.currentRole()))throw BusinessException.forbidden("Hãy dùng tài khoản du khách để tham gia.");
  idem.claim(idempotencyKey,"POST /api/v1/tours/"+tourId+"/join"); // thiếu key -> 400; retry cùng key vẫn trả kết quả tham gia
  return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(svc.join(tourId,UserContext.currentUserId()),"Đã tham gia tour."));}
 @Operation(summary="Tour tôi đã tham gia") @GetMapping("/mine")
 public ApiResponse<List<TourDto>> mine(){return ApiResponse.ok(svc.myTours(UserContext.currentUserId()));}
}
