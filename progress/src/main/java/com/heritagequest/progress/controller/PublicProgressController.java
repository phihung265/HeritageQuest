package com.heritagequest.progress.controller;

import com.heritagequest.progress.common.ApiResponse;
import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.config.UserContext;
import com.heritagequest.progress.dto.HistoryPageDto;
import com.heritagequest.progress.dto.TourProgressDetailDto;
import com.heritagequest.progress.dto.TourProgressDto;
import com.heritagequest.progress.dto.UnlockedContentDto;
import com.heritagequest.progress.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API công khai cho Tourist — Client gọi qua Gateway, Gateway verify JWT rồi
 * inject {@code X-User-Id} / {@code X-User-Role} (contract v1.0 mục 2).
 * Service đọc user từ header, không verify lại JWT.
 */
@RestController
@RequestMapping("/api/v1/progress")
@Tag(name = "Public — Tourist Progress", description = "API cho Tourist xem tiến độ, nội dung đã mở khóa và lịch sử")
public class PublicProgressController {

    private final ProgressService progressService;

    public PublicProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    /** Lấy userId từ header Gateway inject; thiếu header → 401. */
    private String requireUserId() {
        String userId = UserContext.currentUserId();
        if (userId == null || userId.isBlank()) {
            throw BusinessException.unauthorized(
                    "Thiếu header X-User-Id — request phải đi qua Gateway sau khi đăng nhập.");
        }
        return userId;
    }

    @Operation(summary = "Danh sách tiến độ các tour của người dùng")
    @GetMapping("/tours")
    public ResponseEntity<ApiResponse<List<TourProgressDto>>> getMyTours() {
        List<TourProgressDto> tours = progressService.getUserTours(requireUserId());
        return ResponseEntity.ok(ApiResponse.ok(tours, "Lấy danh sách tiến độ tour thành công."));
    }

    @Operation(summary = "Chi tiết tiến độ một tour (kèm trạng thái từng nhiệm vụ)")
    @GetMapping("/tours/{tourId}")
    public ResponseEntity<ApiResponse<TourProgressDetailDto>> getTourDetail(@PathVariable String tourId) {
        TourProgressDetailDto detail = progressService.getTourDetail(requireUserId(), tourId);
        return ResponseEntity.ok(ApiResponse.ok(detail, "Lấy chi tiết tiến độ tour thành công."));
    }

    @Operation(summary = "Nội dung đã mở khóa (lọc theo tour nếu có tourId)")
    @GetMapping("/unlocked-content")
    public ResponseEntity<ApiResponse<List<UnlockedContentDto>>> getUnlockedContent(
            @RequestParam(required = false) String tourId) {
        List<UnlockedContentDto> items = progressService.getUnlockedContent(requireUserId(), tourId);
        return ResponseEntity.ok(ApiResponse.ok(items, "Lấy nội dung đã mở khóa thành công."));
    }

    @Operation(summary = "Lịch sử trải nghiệm (phân trang, mới nhất trước)")
    @GetMapping("/history")
    public ResponseEntity<ApiResponse<HistoryPageDto>> getHistory(
            @RequestParam(required = false) String tourId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0) {
            throw BusinessException.badRequest("page không được âm.");
        }
        if (size < 1 || size > 100) {
            throw BusinessException.badRequest("size phải trong khoảng 1–100.");
        }
        HistoryPageDto history = progressService.getHistory(requireUserId(), tourId, page, size);
        return ResponseEntity.ok(ApiResponse.ok(history, "Lấy lịch sử trải nghiệm thành công."));
    }
}
