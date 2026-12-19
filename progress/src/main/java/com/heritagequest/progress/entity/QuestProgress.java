package com.heritagequest.progress.entity;

import com.heritagequest.progress.enums.QuestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Tiến độ của một người dùng với một nhiệm vụ trong một tour.
 * Một user chỉ có 1 dòng cho mỗi (tour, quest) — UNIQUE(user_id, tour_id, quest_id).
 *
 * <p>Chuyển trạng thái chỉ đi một chiều: NOT_STARTED → IN_PROGRESS → COMPLETED.
 */
@Entity
@Table(name = "quest_progress",
        uniqueConstraints = @UniqueConstraint(name = "uq_user_tour_quest",
                columnNames = {"user_id", "tour_id", "quest_id"}))
public class QuestProgress {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 128)
    private String userId;

    @Column(name = "tour_id", nullable = false, length = 64)
    private String tourId;

    @Column(name = "quest_id", nullable = false, length = 64)
    private String questId;

    @Column(name = "poi_id", length = 64)
    private String poiId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QuestStatus status = QuestStatus.NOT_STARTED;

    @Column(name = "earned_points", nullable = false)
    private int earnedPoints;

    /** Mã check-in đã hoàn thành nhiệm vụ này (để đối chiếu trùng lặp). */
    @Column(name = "check_in_id", length = 64)
    private String checkInId;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public QuestStatus getStatus() {
        return status;
    }

    public void setStatus(QuestStatus status) {
        this.status = status;
    }

    public int getEarnedPoints() {
        return earnedPoints;
    }

    public void setEarnedPoints(int earnedPoints) {
        this.earnedPoints = earnedPoints;
    }

    public String getCheckInId() {
        return checkInId;
    }

    public void setCheckInId(String checkInId) {
        this.checkInId = checkInId;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
