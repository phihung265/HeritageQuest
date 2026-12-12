package com.heritagequest.progress.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Tiến độ tổng của một tour (API public cho Tourist). */
public class TourProgressDto {

    private String tourId;
    private int totalQuests;
    private int completedQuests;
    private BigDecimal progressPercent;
    private String status;
    private Instant startedAt;
    private Instant completedAt;

    public TourProgressDto() {
    }

    public TourProgressDto(String tourId, int totalQuests, int completedQuests,
                           BigDecimal progressPercent, String status,
                           Instant startedAt, Instant completedAt) {
        this.tourId = tourId;
        this.totalQuests = totalQuests;
        this.completedQuests = completedQuests;
        this.progressPercent = progressPercent;
        this.status = status;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public String getTourId() {
        return tourId;
    }

    public void setTourId(String tourId) {
        this.tourId = tourId;
    }

    public int getTotalQuests() {
        return totalQuests;
    }

    public void setTotalQuests(int totalQuests) {
        this.totalQuests = totalQuests;
    }

    public int getCompletedQuests() {
        return completedQuests;
    }

    public void setCompletedQuests(int completedQuests) {
        this.completedQuests = completedQuests;
    }

    public BigDecimal getProgressPercent() {
        return progressPercent;
    }

    public void setProgressPercent(BigDecimal progressPercent) {
        this.progressPercent = progressPercent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }
}
