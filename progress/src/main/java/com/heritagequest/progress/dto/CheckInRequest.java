package com.heritagequest.progress.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/**
 * Body của {@code POST /internal/v1/progress/check-in} — đúng contract v1.0 mục 4.3.
 * Check-in Service gửi sau khi đã xác thực 7 tiêu chí hợp lệ.
 */
public class CheckInRequest {

    @NotBlank(message = "checkInId không được để trống")
    private String checkInId;

    @NotBlank(message = "userId không được để trống")
    private String userId;

    @NotBlank(message = "tourId không được để trống")
    private String tourId;

    @NotBlank(message = "questId không được để trống")
    private String questId;

    @NotBlank(message = "poiId không được để trống")
    private String poiId;

    /** Thời điểm check-in được xác thực (ISO-8601, VD: 2026-11-11T08:30:15Z). */
    @NotNull(message = "verifiedAt không được để trống")
    private OffsetDateTime verifiedAt;

    @NotNull(message = "earnedPoints không được để trống")
    @Min(value = 0, message = "earnedPoints không được âm")
    private Integer earnedPoints;

    public String getCheckInId() {
        return checkInId;
    }

    public void setCheckInId(String checkInId) {
        this.checkInId = checkInId;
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

    public String getPoiId() {
        return poiId;
    }

    public void setPoiId(String poiId) {
        this.poiId = poiId;
    }

    public OffsetDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(OffsetDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Integer getEarnedPoints() {
        return earnedPoints;
    }

    public void setEarnedPoints(Integer earnedPoints) {
        this.earnedPoints = earnedPoints;
    }
}
