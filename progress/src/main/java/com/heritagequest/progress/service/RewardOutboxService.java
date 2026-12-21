package com.heritagequest.progress.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.heritagequest.progress.client.RewardServiceClient;
import com.heritagequest.progress.common.ApiResponse;
import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.dto.RewardGrantRequest;
import com.heritagequest.progress.entity.ExperienceHistory;
import com.heritagequest.progress.entity.RewardOutbox;
import com.heritagequest.progress.enums.EventType;
import com.heritagequest.progress.enums.OutboxStatus;
import com.heritagequest.progress.repository.ExperienceHistoryRepository;
import com.heritagequest.progress.repository.RewardOutboxRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Gửi yêu cầu trao thưởng sang Reward Service qua outbox.
 *
 * <p>Cơ chế: bản ghi outbox được tạo trong cùng transaction với check-in.
 * Service thử gửi ngay sau đó; nếu Reward Service timeout/không phản hồi,
 * scheduler retry theo backoff hàm mũ: 1 phút → 5 phút → 15 phút → 1 giờ,
 * tối đa 5 lần rồi chuyển DEAD (chờ retry tay).
 */
@Service
public class RewardOutboxService {

    private static final Logger log = LoggerFactory.getLogger(RewardOutboxService.class);

    /** Số lần thử tối đa (kể cả lần gửi ngay đầu tiên). */
    public static final int MAX_ATTEMPTS = 5;

    /** Thời gian chờ trước lần retry tiếp theo, theo số lần đã thử (phút). */
    private static final long[] BACKOFF_MINUTES = {1, 5, 15, 60};

    private final RewardOutboxRepository outboxRepository;
    private final ExperienceHistoryRepository historyRepository;
    private final RewardServiceClient rewardServiceClient;
    private final ObjectMapper objectMapper;

    public RewardOutboxService(RewardOutboxRepository outboxRepository,
                               ExperienceHistoryRepository historyRepository,
                               RewardServiceClient rewardServiceClient,
                               ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.historyRepository = historyRepository;
        this.rewardServiceClient = rewardServiceClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Thời gian chờ trước lần retry tiếp theo, tính theo số lần đã thử.
     *
     * @return Duration chờ, hoặc null nếu đã hết lượt (attempts &gt;= 5 → DEAD).
     */
    public static Duration computeBackoff(int attempts) {
        if (attempts >= MAX_ATTEMPTS) {
            return null;
        }
        int index = Math.min(attempts - 1, BACKOFF_MINUTES.length - 1);
        return Duration.ofMinutes(BACKOFF_MINUTES[index]);
    }

    /** Gửi ngay 1 bản ghi outbox (được gọi sau khi check-in commit xong). */
    @Transactional
    public void attemptSend(String outboxId) {
        RewardOutbox outbox = outboxRepository.findById(outboxId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy outbox " + outboxId));
        if (outbox.getStatus() == OutboxStatus.SENT) {
            return; // đã gửi rồi, không gửi lại
        }
        sendOnce(outbox);
    }

    /** Retry tay một bản ghi (kể cả DEAD — reset lại bộ đếm rồi gửi). */
    @Transactional
    public RewardOutbox manualRetry(String outboxId) {
        RewardOutbox outbox = outboxRepository.findById(outboxId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy outbox " + outboxId));
        if (outbox.getStatus() == OutboxStatus.SENT) {
            throw BusinessException.unprocessable("Yêu cầu trao thưởng này đã gửi thành công, không cần retry.");
        }
        if (outbox.getStatus() == OutboxStatus.DEAD) {
            outbox.setAttempts(0);
            outbox.setLastError(null);
            log.info("Reset outbox {} từ DEAD về PENDING để retry tay", outboxId);
        }
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setNextRetryAt(null);
        outboxRepository.save(outbox);
        sendOnce(outbox);
        return outbox;
    }

    /** Quét mỗi 5 giây. Từng bản ghi vẫn phải chờ đủ thời gian backoff. */
    @Scheduled(fixedDelay = 5_000)
    @Transactional
    public void retryDue() {
        List<RewardOutbox> due = outboxRepository.findDueForRetry(Instant.now());
        if (due.isEmpty()) {
            return;
        }
        log.info("Scheduler retry trao thưởng: {} bản ghi tới hạn", due.size());
        for (RewardOutbox outbox : due) {
            try {
                sendOnce(outbox);
            } catch (Exception e) {
                // Một bản ghi lỗi không được chặn các bản ghi khác.
                log.error("Retry outbox {} thất bại (sẽ thử lại sau)", outbox.getId(), e);
            }
        }
    }

    // ------------------------------------------------------------------
    // Gửi 1 lần — cập nhật attempts / status / nextRetryAt theo kết quả.
    // ------------------------------------------------------------------

    private void sendOnce(RewardOutbox outbox) {
        RewardGrantRequest.Queued payload = readPayload(outbox.getPayloadJson());
        outbox.setAttempts(outbox.getAttempts() + 1);
        try {
            // Gửi Idempotency-Key ở header theo Contract v1.0. Key lấy từ
            // payload đã lưu trong outbox nên mọi lần retry dùng đúng cùng
            // một key — Reward Service dựa vào đó để chống cấp thưởng 2 lần.
            ApiResponse<?> response = rewardServiceClient.grantReward(payload.idempotencyKey(), payload.grant());
            if (response != null && response.isSuccess()) {
                outbox.setStatus(OutboxStatus.SENT);
                outbox.setLastError(null);
                outbox.setNextRetryAt(null);
                outboxRepository.save(outbox);
                addHistory(outbox, EventType.REWARD_GRANTED,
                        "Đã trao thưởng thành công (" + outbox.getRewardType() + ")",
                        "Reward Service đã nhận yêu cầu trao " + outbox.getPoints()
                                + " điểm cho nhiệm vụ " + outbox.getQuestId() + ".");
                log.info("Đã gửi trao thưởng thành công: outbox={} user={} points={}",
                        outbox.getId(), outbox.getUserId(), outbox.getPoints());
            } else {
                String reason = response == null ? "Reward Service trả về response rỗng"
                        : "Reward Service trả success=false: " + response.getMessage();
                markFailed(outbox, reason);
            }
        } catch (FeignException e) {
            // Timeout (connect 3s / read 5s) hoặc lỗi HTTP từ Reward Service.
            markFailed(outbox, "Feign " + e.status() + ": " + truncate(e.getMessage()));
        } catch (Exception e) {
            markFailed(outbox, truncate(e.getMessage()));
        }
    }

    private void markFailed(RewardOutbox outbox, String reason) {
        Duration backoff = computeBackoff(outbox.getAttempts());
        if (backoff == null) {
            outbox.setStatus(OutboxStatus.DEAD);
            outbox.setNextRetryAt(null);
            log.warn("Outbox {} đã hết {} lần thử → DEAD. Lý do cuối: {}", outbox.getId(), MAX_ATTEMPTS, reason);
        } else {
            outbox.setStatus(OutboxStatus.FAILED);
            outbox.setNextRetryAt(Instant.now().plus(backoff));
            log.warn("Gửi trao thưởng thất bại (lần {}): outbox={} — retry sau {} phút. Lý do: {}",
                    outbox.getAttempts(), outbox.getId(), backoff.toMinutes(), reason);
        }
        outbox.setLastError(truncate(reason));
        outboxRepository.save(outbox);
        addHistory(outbox, EventType.REWARD_FAILED,
                "Gửi yêu cầu trao thưởng thất bại (lần " + outbox.getAttempts() + ")",
                "Lý do: " + reason + (outbox.getStatus() == OutboxStatus.DEAD
                        ? " Đã hết số lần retry, cần retry tay."
                        : " Sẽ tự retry lúc " + outbox.getNextRetryAt() + "."));
    }

    private void addHistory(RewardOutbox outbox, EventType eventType, String title, String detail) {
        ExperienceHistory history = new ExperienceHistory();
        history.setUserId(outbox.getUserId());
        history.setTourId(outbox.getTourId());
        history.setQuestId(outbox.getQuestId());
        history.setEventType(eventType);
        history.setTitle(title);
        history.setDetail(detail);
        historyRepository.save(history);
    }

    private RewardGrantRequest.Queued readPayload(String json) {
        try {
            return objectMapper.readValue(json, RewardGrantRequest.Queued.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không đọc được payload trao thưởng đã lưu", e);
        }
    }

    private static String truncate(String text) {
        if (text == null) {
            return "Không rõ lý do";
        }
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }
}
