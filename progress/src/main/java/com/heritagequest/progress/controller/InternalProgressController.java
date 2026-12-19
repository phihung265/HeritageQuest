package com.heritagequest.progress.controller;

import com.heritagequest.progress.common.ApiResponse;
import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.dto.CheckInRequest;
import com.heritagequest.progress.dto.CheckInResponseData;
import com.heritagequest.progress.dto.QuestCountRequest;
import com.heritagequest.progress.entity.RewardOutbox;
import com.heritagequest.progress.service.ProgressService;
import com.heritagequest.progress.service.RewardOutboxService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * API nội bộ (service-to-service) — chỉ gọi trong mạng nội bộ, Gateway chặn
 * từ Internet (contract v1.0 mục 1).
 */
@RestController
@RequestMapping("/internal/v1/progress")
@Tag(name = "Internal — Progress", description = "API nội bộ cho Check-in Service và Tour Service")
public class InternalProgressController {

    private static final Logger log = LoggerFactory.getLogger(InternalProgressController.class);

    private final ProgressService progressService;
    private final RewardOutboxService rewardOutboxService;

    public InternalProgressController(ProgressService progressService,
                                      RewardOutboxService rewardOutboxService) {
        this.progressService = progressService;
        this.rewardOutboxService = rewardOutboxService;
    }

    /**
     * Ghi nhận check-in thành công — endpoint của Đào Danh Huy (contract v1.0 mục 4.3).
     *
     * <p>Check-in Service gọi sau khi đã xác thực 7 tiêu chí hợp lệ.
     * Header {@code Idempotency-Key} bắt buộc: gọi lại cùng key trả đúng
     * response cũ (200), không cộng điểm 2 lần. Quest đã COMPLETED với mã
     * check-in khác → 409 CONFLICT.
     */
    @Operation(summary = "Ghi nhận check-in thành công (từ Check-in Service)",
            description = "Cập nhật tiến độ nhiệm vụ/tour, mở khóa nội dung, tạo yêu cầu trao thưởng. "
                    + "Header Idempotency-Key bắt buộc.")
    @PostMapping("/check-in")
    public ResponseEntity<ApiResponse<CheckInResponseData>> checkIn(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CheckInRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw BusinessException.badRequest("Thiếu header bắt buộc: Idempotency-Key.");
        }
        ProgressService.CheckInResult result = progressService.processCheckIn(request, idempotencyKey.trim());

        // Gửi yêu cầu trao thưởng ngay (ngoài transaction check-in).
        // Gửi lỗi cũng không làm hỏng response check-in — outbox sẽ retry sau.
        if (!result.replay()) {
            for (String outboxId : result.outboxIdsToSend()) {
                try {
                    rewardOutboxService.attemptSend(outboxId);
                } catch (Exception e) {
                    log.warn("Gửi ngay trao thưởng thất bại (outbox {}), để scheduler retry sau: {}",
                            outboxId, e.getMessage());
                }
            }
        }

        HttpStatus status = result.replay() ? HttpStatus.OK : HttpStatus.CREATED;
        String message = result.replay()
                ? "Request trùng Idempotency-Key — trả lại kết quả đã ghi nhận trước đó."
                : "Ghi nhận tiến độ check-in thành công.";
        return ResponseEntity.status(status).body(ApiResponse.ok(result.data(), message));
    }

    /**
     * Tour Service gọi để cập nhật tổng số quest của tour (mỗi khi quest thay đổi).
     * Đề xuất đưa vào contract v1.1 — xem README.md.
     */
    @Operation(summary = "Đặt tổng số quest của tour (Tour Service gọi)",
            description = "Cập nhật bảng tour_quest_count và tính lại % cho các user đã có tiến độ ở tour này.")
    @PutMapping("/tours/{tourId}/quest-count")
    public ResponseEntity<ApiResponse<Map<String, Object>>> setQuestCount(
            @PathVariable String tourId,
            @Valid @RequestBody QuestCountRequest request) {
        int total = progressService.setQuestCount(tourId, request.getTotalQuests());
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("tourId", tourId, "totalQuests", total),
                "Đã cập nhật tổng số quest của tour."));
    }

    public record Stage(@NotBlank @Pattern(regexp="[a-z0-9_-]{1,64}") String questId,
                        @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String contentId) {}
    public record Definition(@NotNull @Min(1) Integer revision, @NotNull @Size(min=1,max=30) List<@NotNull @Valid Stage> stages) {}

    @PutMapping("/tours/{tourId}/definition")
    @Operation(summary="Đồng bộ số chặng và quy tắc mở khóa khi xuất bản tour mới")
    public ApiResponse<?> define(@PathVariable @Pattern(regexp="trip-[0-9a-f-]{36}") String tourId,
                                  @RequestBody @Valid Definition definition) {
        var content = new java.util.LinkedHashMap<String,String>();
        for (var stage : definition.stages()) {
            if (content.containsKey(stage.questId())) throw BusinessException.badRequest("Trùng mã chặng.");
            content.put(stage.questId(),stage.contentId());
        }
        progressService.defineTour(tourId,definition.revision(),content);
        return ApiResponse.ok(Map.of("tourId",tourId,"revision",definition.revision(),"totalQuests",content.size()),"Đã cấu hình hành trình.");
    }

    /** Retry tay một yêu cầu trao thưởng (kể cả bản ghi đã DEAD). */
    @Operation(summary = "Retry tay một yêu cầu trao thưởng trong outbox")
    @PostMapping("/reward-outbox/{id}/retry")
    public ResponseEntity<ApiResponse<Map<String, Object>>> retryRewardOutbox(@PathVariable String id) {
        RewardOutbox outbox = rewardOutboxService.manualRetry(id);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("outboxId", outbox.getId(),
                        "status", outbox.getStatus().name(),
                        "attempts", outbox.getAttempts()),
                "Đã thử gửi lại yêu cầu trao thưởng."));
    }
}
