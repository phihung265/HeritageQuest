package com.heritagequest.reward_service.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RewardModels {
    public static final int MAX_USER_ID_LENGTH = 128;
    public static final int MAX_TOUR_QUEST_ID_LENGTH = 128;

    private RewardModels() {}

    public record GrantRequest(
            @NotBlank @Size(max = 100) String checkInId,
            @NotBlank @Size(max = MAX_USER_ID_LENGTH) String userId,
            @NotBlank @Size(max = MAX_TOUR_QUEST_ID_LENGTH) String tourId,
            @NotBlank @Size(max = MAX_TOUR_QUEST_ID_LENGTH) String questId,
            @NotNull @PositiveOrZero Integer earnedPoints,
            @NotNull Boolean isTourCompleted) {}

    public enum BadgeRule { QUEST_COUNT, TOUR_COMPLETED }

    public record BadgeInput(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{0,39}") String code,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 500) String description,
            @NotNull BadgeRule rule,
            @NotNull @Positive Integer threshold,
            @NotNull Boolean active) {}

    public record BadgeView(String code, String name, String description, BadgeRule rule,
                            int threshold, boolean active) {}

    public record EarnedBadge(String code, String name, String description, Instant awardedAt) {}

    public record GrantReceipt(UUID transactionId, int earnedPoints, List<String> awardedBadgeCodes) {}

    public record ProgressRewardSummary(String userId, long totalPoints, List<EarnedBadge> badges) {}

    @Schema(description = "Rank within one tour. Tied users share the same rank.")
    public record RankingEntry(long rank, String userId, long points) {}
}
