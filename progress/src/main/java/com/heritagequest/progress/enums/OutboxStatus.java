package com.heritagequest.progress.enums;

/** Trạng thái một bản ghi outbox gửi yêu cầu trao thưởng sang Reward Service. */
public enum OutboxStatus {
    /** Đang chờ gửi (gửi ngay thất bại hoặc chưa tới lượt retry). */
    PENDING,
    /** Đã gửi thành công, Reward Service đã nhận. */
    SENT,
    /** Gửi thất bại, còn trong vòng retry (attempts &lt; 5). */
    FAILED,
    /** Hết số lần retry (5 lần) — cần can thiệp thủ công (API retry tay). */
    DEAD
}
