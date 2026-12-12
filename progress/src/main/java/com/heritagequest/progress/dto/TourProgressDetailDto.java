package com.heritagequest.progress.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Chi tiết tiến độ tour: tổng quan + trạng thái từng nhiệm vụ. */
public class TourProgressDetailDto {

    private String tourId;
    private int totalQuests;
    private int completedQuests;
    private BigDecimal progressPercent;
    private String status;
    private Instant startedAt;
    private Instant completedAt;
    private List<QuestProgressDto> quests;

    public TourProgressDetailDto() {
    }

    public TourProgressDetailDto(TourProgressDto base, List<QuestProgressDto> quests) {
        this.tourId = base.getTourId();
        this.totalQuests = base.getTotalQuests();
        this.completedQuests = base.getCompletedQuests();
        this.progressPercent = base.getProgressPercent();
        this.status = base.getStatus();
        this.startedAt = base.getStartedAt();
        this.completedAt = base.getCompletedAt();
        this.quests = quests;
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

    public List<QuestProgressDto> getQuests() {
        return quests;
    }

    public void setQuests(List<QuestProgressDto> quests) {
        this.quests = quests;
    }
}
