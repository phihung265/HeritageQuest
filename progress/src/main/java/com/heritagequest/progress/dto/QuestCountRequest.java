package com.heritagequest.progress.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Body của {@code PUT /internal/v1/progress/tours/{tourId}/quest-count}. */
public class QuestCountRequest {

    @NotNull(message = "totalQuests không được để trống")
    @Min(value = 0, message = "totalQuests không được âm")
    private Integer totalQuests;

    public Integer getTotalQuests() {
        return totalQuests;
    }

    public void setTotalQuests(Integer totalQuests) {
        this.totalQuests = totalQuests;
    }
}
