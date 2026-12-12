package com.heritagequest.progress.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RewardGrantRequest(String userId, String tourId, String questId, String checkInId,
                                 int earnedPoints, @JsonProperty("isTourCompleted") boolean tourCompleted) {
    public record Queued(String idempotencyKey, RewardGrantRequest grant) {}
}
