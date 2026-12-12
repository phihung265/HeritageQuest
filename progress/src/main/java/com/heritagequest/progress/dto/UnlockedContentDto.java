package com.heritagequest.progress.dto;

import java.time.Instant;

/** Một nội dung đã mở khóa (API public cho Tourist). */
public class UnlockedContentDto {

    private String contentId;
    private String tourId;
    private String questId;
    private String source;
    private Instant unlockedAt;

    public UnlockedContentDto() {
    }

    public UnlockedContentDto(String contentId, String tourId, String questId, String source, Instant unlockedAt) {
        this.contentId = contentId;
        this.tourId = tourId;
        this.questId = questId;
        this.source = source;
        this.unlockedAt = unlockedAt;
    }

    public String getContentId() {
        return contentId;
    }

    public void setContentId(String contentId) {
        this.contentId = contentId;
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

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Instant getUnlockedAt() {
        return unlockedAt;
    }

    public void setUnlockedAt(Instant unlockedAt) {
        this.unlockedAt = unlockedAt;
    }
}
