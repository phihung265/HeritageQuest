package com.heritagequest.progress.entity;

import com.heritagequest.progress.enums.TriggerType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Quy tắc mở khóa nội dung — dữ liệu cấu hình, do admin/nhóm nội dung seed sẵn.
 *
 * <p>Ví dụ: tour-101 + quest-201 + QUEST_COMPLETED → cnt-001-secret-audio.
 * Tour hoàn thành: tour-101 + questId NULL + TOUR_COMPLETED → cnt-101-....
 */
@Entity
@Table(name = "content_unlock_rules")
public class ContentUnlockRule {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "tour_id", nullable = false, length = 64)
    private String tourId;

    /** Null khi quy tắc áp cho toàn tour (TOUR_COMPLETED). */
    @Column(name = "quest_id", length = 64)
    private String questId;

    @Column(name = "content_id", nullable = false, length = 64)
    private String contentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 20)
    private TriggerType triggerType;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public TriggerType getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(TriggerType triggerType) {
        this.triggerType = triggerType;
    }
}
