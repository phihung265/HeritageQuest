package com.heritagequest.progress.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/**
 * Phần {@code data} của response check-in — đúng contract v1.0 mục 4.3:
 * {@code {tourProgressPercent, questStatus, unlockedContentIds, isTourCompleted}}.
 */
public class CheckInResponseData {

    private BigDecimal tourProgressPercent;
    private String questStatus;
    private List<String> unlockedContentIds;
    private boolean isTourCompleted;

    public CheckInResponseData() {
    }

    public CheckInResponseData(BigDecimal tourProgressPercent, String questStatus,
                               List<String> unlockedContentIds, boolean isTourCompleted) {
        this.tourProgressPercent = tourProgressPercent;
        this.questStatus = questStatus;
        this.unlockedContentIds = unlockedContentIds;
        this.isTourCompleted = isTourCompleted;
    }

    public BigDecimal getTourProgressPercent() {
        return tourProgressPercent;
    }

    public void setTourProgressPercent(BigDecimal tourProgressPercent) {
        this.tourProgressPercent = tourProgressPercent;
    }

    public String getQuestStatus() {
        return questStatus;
    }

    public void setQuestStatus(String questStatus) {
        this.questStatus = questStatus;
    }

    public List<String> getUnlockedContentIds() {
        return unlockedContentIds;
    }

    public void setUnlockedContentIds(List<String> unlockedContentIds) {
        this.unlockedContentIds = unlockedContentIds;
    }

    @JsonProperty("isTourCompleted")
    public boolean isTourCompleted() {
        return isTourCompleted;
    }

    @JsonProperty("isTourCompleted")
    public void setTourCompleted(boolean tourCompleted) {
        isTourCompleted = tourCompleted;
    }
}
