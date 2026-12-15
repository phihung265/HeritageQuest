package com.heritagequest.reward_service.api;

import static com.heritagequest.reward_service.api.RewardModels.MAX_TOUR_QUEST_ID_LENGTH;
import static com.heritagequest.reward_service.api.RewardModels.MAX_USER_ID_LENGTH;

import com.heritagequest.reward_service.api.RewardModels.*;
import com.heritagequest.reward_service.service.RewardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class RewardController {
    private static final String PUBLIC = "/api/v1/rewards";
    private static final String ADMIN = PUBLIC + "/admin/badges";
    private static final String INTERNAL = "/internal/v1/rewards";
    private final RewardService service;

    public RewardController(RewardService service) {
        this.service = service;
    }

    @GetMapping(PUBLIC + "/ping")
    public ApiResponse<Map<String, String>> ping() {
        return ApiResponse.ok(Map.of("service", "reward-service"), "Reward Service is running");
    }

    @Operation(summary = "Current user's points and badges", description = "Gateway supplies X-User-Id.")
    @GetMapping(PUBLIC + "/me")
    public ApiResponse<ProgressRewardSummary> summary(@RequestHeader(value = "X-User-Id", required = false) String userId) {
        return ApiResponse.ok(service.summary(requireUser(userId)), "Rewards retrieved.");
    }

    @GetMapping(PUBLIC + "/tours/{tourId}/leaderboard")
    public ApiResponse<List<RankingEntry>> leaderboard(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable @Size(max = MAX_TOUR_QUEST_ID_LENGTH) String tourId,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        requireUser(userId);
        return ApiResponse.ok(service.leaderboard(tourId, limit), "Leaderboard retrieved.");
    }

    @Operation(summary = "Grant rewards for a verified quest", description = """
            Internal only. The first accepted request returns 201. An identical UUID v4 retry returns 200
            with the original receipt. Key reuse with different data or a duplicate quest returns 409.
            """)
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reward created", useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Previous receipt returned", useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid key or body", content = @Content(schema = @Schema(implementation = ApiErrors.ErrorEnvelope.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicting key or duplicate reward", content = @Content(schema = @Schema(implementation = ApiErrors.ErrorEnvelope.class)))
    })
    @PostMapping(value = INTERNAL + "/grant", consumes = "application/json")
    public ResponseEntity<ApiResponse<GrantReceipt>> grant(
            @Parameter(required = true, description = "UUID v4, reused for retries", schema = @Schema(format = "uuid"))
            @RequestHeader(value = "Idempotency-Key", required = false) String key,
            @Valid @RequestBody GrantRequest request) {
        var result = service.grant(requireKey(key), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.ok(result.receipt(), "Reward recorded."));
    }

    @GetMapping(ADMIN)
    public ApiResponse<List<BadgeView>> badgeCatalog(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(userId, role);
        return ApiResponse.ok(service.badgeCatalog(), "Badge catalog retrieved.");
    }

    @PostMapping(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BadgeView> createBadge(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @Valid @RequestBody BadgeInput input) {
        requireAdmin(userId, role);
        return ApiResponse.ok(service.createBadge(input), "Badge created.");
    }

    @PutMapping(ADMIN + "/{code}")
    public ApiResponse<BadgeView> updateBadge(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable String code, @Valid @RequestBody BadgeInput input) {
        requireAdmin(userId, role);
        return ApiResponse.ok(service.updateBadge(code, input), "Badge updated.");
    }

    private String requireUser(String userId) {
        if (userId == null || userId.isBlank() || userId.length() > MAX_USER_ID_LENGTH) {
            throw new ApiProblem(HttpStatus.UNAUTHORIZED, "USER_REQUIRED", "A valid X-User-Id is required.");
        }
        return userId;
    }

    private void requireAdmin(String userId, String role) {
        requireUser(userId);
        if (!"ADMIN".equals(role)) {
            throw new ApiProblem(HttpStatus.FORBIDDEN, "ADMIN_REQUIRED", "This operation requires the ADMIN role.");
        }
    }

    private UUID requireKey(String key) {
        if (key != null && key.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")) {
            return UUID.fromString(key);
        }
        throw new ApiProblem(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must be a UUID v4.");
    }
}
