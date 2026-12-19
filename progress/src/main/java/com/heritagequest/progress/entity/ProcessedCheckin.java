package com.heritagequest.progress.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Bảng idempotency cho API check-in (contract v1.0 mục 2).
 *
 * <p>Mỗi lần Check-in Service gọi kèm {@code Idempotency-Key} sẽ lưu 1 dòng:
 * lần gọi lại với cùng key trả về đúng {@code responseJson} đã lưu, KHÔNG xử lý
 * lại (không cộng điểm 2 lần, không mở khóa 2 lần).
 */
@Entity
@Table(name = "processed_checkins",
        uniqueConstraints = @UniqueConstraint(name = "uq_idempotency_key", columnNames = {"idempotency_key"}))
public class ProcessedCheckin {

    /** Mã check-in từ Check-in Service (vd: chk-9999). */
    @Id
    @Column(name = "check_in_id", length = 64)
    private String checkInId;

    /** Giá trị header Idempotency-Key của lần gọi đầu tiên. */
    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "user_id", nullable = false, length = 128)
    private String userId;

    @Column(name = "tour_id", nullable = false, length = 64)
    private String tourId;

    @Column(name = "quest_id", nullable = false, length = 64)
    private String questId;

    @Column(name = "request_payload", length = 512)
    private String requestPayload;

    public String getRequestPayload() { return requestPayload; }
    public void setRequestPayload(String payload) { this.requestPayload = payload; }

    /** Toàn bộ JSON của response đã trả (CheckInResponseData) — để replay. */
    @Column(name = "response_json", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    private String responseJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public String getCheckInId() {
        return checkInId;
    }

    public void setCheckInId(String checkInId) {
        this.checkInId = checkInId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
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

    public String getResponseJson() {
        return responseJson;
    }

    public void setResponseJson(String responseJson) {
        this.responseJson = responseJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
