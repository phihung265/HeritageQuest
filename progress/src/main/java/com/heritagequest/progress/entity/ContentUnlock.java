package com.heritagequest.progress.entity;

import com.heritagequest.progress.enums.TriggerType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Một nội dung đã được mở khóa cho người dùng.
 * Một user chỉ mở khóa mỗi content một lần (UNIQUE user_id, content_id).
 */
@Entity
@Table(name = "content_unlocks",
        uniqueConstraints = @UniqueConstraint(name = "uq_user_content",
                columnNames = {"user_id", "content_id"}))
public class ContentUnlock {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 128)
    private String userId;

    @Column(name = "tour_id", nullable = false, length = 64)
    private String tourId;

    /** Quest đã kích hoạt mở khóa; null nếu mở khóa do hoàn thành tour. */
    @Column(name = "quest_id", length = 64)
    private String questId;

    @Column(name = "content_id", nullable = false, length = 64)
    private String contentId;

    @Column(name = "unlocked_at", nullable = false)
    private Instant unlockedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private TriggerType source;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (unlockedAt == null) {
            unlockedAt = Instant.now();
        }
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

    public String getContentId() {
        return contentId;
    }

    public void setContentId(String contentId) {
        this.contentId = contentId;
    }

    public Instant getUnlockedAt() {
        return unlockedAt;
    }

    public void setUnlockedAt(Instant unlockedAt) {
        this.unlockedAt = unlockedAt;
    }

    public TriggerType getSource() {
        return source;
    }

    public void setSource(TriggerType source) {
        this.source = source;
    }
}
