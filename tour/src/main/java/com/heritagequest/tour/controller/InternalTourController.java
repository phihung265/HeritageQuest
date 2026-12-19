package com.heritagequest.tour.controller;
import com.heritagequest.tour.common.ApiResponse;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.service.TourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import java.util.List;
/** API nội bộ service-to-service (Gateway chặn từ Internet — contract v1.0 mục 1). */
@RestController @RequestMapping("/internal/v1/tours")
@Tag(name="Internal — Tour",description="Check-in/Progress Service gọi")
public class InternalTourController{
 private final TourService svc; public InternalTourController(TourService s){svc=s;}
 @Operation(summary="Xác minh quest thuộc tour + user đã tham gia (contract v1.0 mục 4 API 2)")
 @GetMapping("/{tourId}/quests/{questId}/verify")
 public ApiResponse<VerifyDto> verify(@PathVariable String tourId,@PathVariable String questId,
   @RequestParam(required=false) String userId){
  if(userId==null||userId.isBlank()) throw com.heritagequest.tour.common.BusinessException.badRequest("Thiếu userId.");
  return ApiResponse.ok(svc.verify(tourId,questId,userId));}
 @Operation(summary="Kiểm tra user đã tham gia tour chưa")
 @GetMapping("/{tourId}/participants/{userId}")
 public ApiResponse<ParticipantDto> participant(@PathVariable String tourId,@PathVariable String userId){
  return ApiResponse.ok(svc.checkParticipant(tourId,userId));}
 @Operation(summary="Tổng số quest ACTIVE của tour (Progress Service lấy để tính %)")
 @GetMapping("/{tourId}/quest-count")
 public ApiResponse<QuestCountDto> questCount(@PathVariable String tourId){return ApiResponse.ok(svc.questCount(tourId));}
 @Operation(summary="Chi tiết tour nội bộ") @GetMapping("/{tourId}")
 public ApiResponse<TourDto> detail(@PathVariable String tourId){return ApiResponse.ok(svc.getTour(tourId,false));}
 @Operation(summary="Nhiệm vụ ACTIVE của tour nội bộ") @GetMapping("/{tourId}/quests")
 public ApiResponse<List<QuestDto>> quests(@PathVariable String tourId){return ApiResponse.ok(svc.listQuests(tourId,true));}
}
