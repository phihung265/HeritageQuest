package com.heritagequest.progress.dto;

import java.time.Instant;

/** Trạng thái một nhiệm vụ trong tour (API public cho Tourist). */
public class QuestProgressDto {

    private String questId;
    private String poiId;
    private String status;
    private int earnedPoints;
    private Instant completedAt;

    public QuestProgressDto() {
    }

    public QuestProgressDto(String questId, String poiId, String status, int earnedPoints, Instant completedAt) {
        this.questId = questId;
        this.poiId = poiId;
        this.status = status;
        this.earnedPoints = earnedPoints;
        this.completedAt = completedAt;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getEarnedPoints() {
        return earnedPoints;
    }

    public void setEarnedPoints(int earnedPoints) {
        this.earnedPoints = earnedPoints;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }
}
