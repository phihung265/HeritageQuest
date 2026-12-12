package com.heritagequest.progress.dto;

import java.time.Instant;

/** Một dòng lịch sử trải nghiệm (API public cho Tourist). */
public class HistoryDto {

    private String eventType;
    private String title;
    private String detail;
    private String tourId;
    private String questId;
    private Instant createdAt;

    public HistoryDto() {
    }

    public HistoryDto(String eventType, String title, String detail, String tourId, String questId,
                      Instant createdAt) {
        this.eventType = eventType;
        this.title = title;
        this.detail = detail;
        this.tourId = tourId;
        this.questId = questId;
        this.createdAt = createdAt;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
