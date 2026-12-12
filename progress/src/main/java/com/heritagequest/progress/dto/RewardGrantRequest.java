package com.heritagequest.progress.dto;

/**
 * Payload gửi sang Reward Service để yêu cầu trao thưởng.
 *
 * <p><b>⚠ GIẢ ĐỊNH CHƯA CÓ TRONG CONTRACT v1.0:</b> endpoint
 * {@code POST /internal/v1/rewards/grant} và cấu trúc payload này là do
 * Progress Service tự đề xuất — chủ Reward Service cần chốt lại (xem README.md).
 */
public class RewardGrantRequest {

    private String userId;
    private String tourId;
    private String questId;
    private String checkInId;
    private int points;
    private String rewardType;
    private String idempotencyKey;

    public RewardGrantRequest() {
    }

    public RewardGrantRequest(String userId, String tourId, String questId, String checkInId,
                              int points, String rewardType, String idempotencyKey) {
        this.userId = userId;
        this.tourId = tourId;
        this.questId = questId;
        this.checkInId = checkInId;
        this.points = points;
        this.rewardType = rewardType;
        this.idempotencyKey = idempotencyKey;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTourId() {
        return tourId;
    }

    public void setTourId(String tourId) {
        this.tourId = tourId;
    }

    public String getQuestId() {
        return questId;
    }

    public void setQuestId(String questId) {
        this.questId = questId;
    }

    public String getCheckInId() {
        return checkInId;
    }

    public void setCheckInId(String checkInId) {
        this.checkInId = checkInId;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = points;
    }

    public String getRewardType() {
        return rewardType;
    }

    public void setRewardType(String rewardType) {
        this.rewardType = rewardType;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
}
