package com.heritagequest.progress.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Tổng số nhiệm vụ của mỗi tour.
 *
 * <p>Vì payload check-in (contract v1.0) không mang theo tổng số quest, service
 * cần bảng này để tính phần trăm hoàn thành tour. Tour Service cập nhật qua
 * {@code PUT /internal/v1/progress/tours/{tourId}/quest-count} mỗi khi số
 * lượng quest của tour thay đổi (đề xuất đưa vào contract v1.1 — xem README).
 */
@Entity
@Table(name = "tour_quest_count")
public class TourQuestCount {

    @Id
    @Column(name = "tour_id", length = 64)
    private String tourId;

    @Column(name = "total_quests", nullable = false)
    private int totalQuests;

    @Column(name = "definition_revision")
    private Integer definitionRevision;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Integer getDefinitionRevision() {
        return definitionRevision;
    }

    public void setDefinitionRevision(Integer definitionRevision) {
        this.definitionRevision = definitionRevision;
    }

    @PrePersist
    protected void onCreate() {
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
