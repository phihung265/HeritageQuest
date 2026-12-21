package com.heritagequest.progress.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.heritagequest.progress.client.RewardServiceClient;
import com.heritagequest.progress.common.ApiResponse;
import com.heritagequest.progress.entity.RewardOutbox;
import com.heritagequest.progress.enums.OutboxStatus;
import com.heritagequest.progress.enums.RewardType;
import com.heritagequest.progress.repository.ExperienceHistoryRepository;
import com.heritagequest.progress.repository.RewardOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test cho outbox trao thưởng: backoff, gửi thành công/thất bại,
 * hết lượt retry (DEAD), retry tay và scheduler.
 */
@ExtendWith(MockitoExtension.class)
class RewardOutboxServiceTest {

    @Mock
    private RewardOutboxRepository outboxRepository;
    @Mock
    private ExperienceHistoryRepository historyRepository;
    @Mock
    private RewardServiceClient rewardServiceClient;

    private RewardOutboxService outboxService;

    private static final String PAYLOAD_JSON = """
            {"idempotencyKey":"a39eb49e-991c-4c1d-8089-50f844fa649a","grant":{
            "userId":"usr-888","tourId":"tour-101","questId":"quest-201","checkInId":"chk-1001",
            "earnedPoints":50,"isTourCompleted":false}}
            """;

    @BeforeEach
    void setUp() {
        outboxService = new RewardOutboxService(outboxRepository, historyRepository,
                rewardServiceClient, new ObjectMapper());
    }

    private RewardOutbox outbox(OutboxStatus status, int attempts) {
        RewardOutbox o = new RewardOutbox();
        o.setId("outbox-1");
        o.setUserId("usr-888");
        o.setTourId("tour-101");
        o.setQuestId("quest-201");
        o.setRewardType(RewardType.QUEST);
        o.setPoints(50);
        o.setPayloadJson(PAYLOAD_JSON);
        o.setStatus(status);
        o.setAttempts(attempts);
        return o;
    }

    // ------------------------------------------------------------------
    // Backoff: 1p -> 5p -> 15p -> 1h, hết 5 lần thì DEAD (null)
    // ------------------------------------------------------------------

    @Test
    void computeBackoff_followsSchedule() {
        assertEquals(Duration.ofMinutes(1), RewardOutboxService.computeBackoff(1));
        assertEquals(Duration.ofMinutes(5), RewardOutboxService.computeBackoff(2));
        assertEquals(Duration.ofMinutes(15), RewardOutboxService.computeBackoff(3));
        assertEquals(Duration.ofMinutes(60), RewardOutboxService.computeBackoff(4));
        assertNull(RewardOutboxService.computeBackoff(5));
        assertNull(RewardOutboxService.computeBackoff(6));
    }

    // ------------------------------------------------------------------
    // Gửi thành công -> SENT, attempts +1, ghi lịch sử REWARD_GRANTED
    // ------------------------------------------------------------------

    @Test
    void attemptSend_success_marksSent() {
        RewardOutbox o = outbox(OutboxStatus.PENDING, 0);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenReturn(ApiResponse.ok(null, "Đã trao thưởng"));

        outboxService.attemptSend("outbox-1");

        ArgumentCaptor<RewardOutbox> captor = ArgumentCaptor.forClass(RewardOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(OutboxStatus.SENT, captor.getValue().getStatus());
        assertEquals(1, captor.getValue().getAttempts());
        assertNull(captor.getValue().getNextRetryAt());
        verify(historyRepository).save(any());
    }

    // ------------------------------------------------------------------
    // Header Idempotency-Key (Contract v1.0) phải bằng key trong payload
    // ------------------------------------------------------------------

    @Test
    void attemptSend_sendsIdempotencyKeyHeaderMatchingPayload() {
        RewardOutbox o = outbox(OutboxStatus.PENDING, 0);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenReturn(ApiResponse.ok(null, "Đã trao thưởng"));

        outboxService.attemptSend("outbox-1");

        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<com.heritagequest.progress.dto.RewardGrantRequest> bodyCaptor =
                ArgumentCaptor.forClass(com.heritagequest.progress.dto.RewardGrantRequest.class);
        verify(rewardServiceClient).grantReward(headerCaptor.capture(), bodyCaptor.capture());
        assertEquals("a39eb49e-991c-4c1d-8089-50f844fa649a", headerCaptor.getValue());
        assertEquals(50, bodyCaptor.getValue().earnedPoints());
    }

    // ------------------------------------------------------------------
    // Chống cấp thưởng 2 lần: retry sau thất bại dùng đúng cùng một key
    // ------------------------------------------------------------------

    @Test
    void retryAfterFailure_reusesSameIdempotencyKey() {
        RewardOutbox o = outbox(OutboxStatus.PENDING, 0);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any()))
                .thenThrow(new RuntimeException("Read timed out"))
                .thenReturn(ApiResponse.ok(null, "Đã trao thưởng"));

        outboxService.attemptSend("outbox-1"); // lần 1: timeout, chưa rõ Reward đã cấp chưa
        outboxService.manualRetry("outbox-1"); // lần 2: retry với cùng key -> không cấp trùng

        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        verify(rewardServiceClient, org.mockito.Mockito.times(2))
                .grantReward(headerCaptor.capture(), any());
        assertEquals(List.of("a39eb49e-991c-4c1d-8089-50f844fa649a", "a39eb49e-991c-4c1d-8089-50f844fa649a"), headerCaptor.getAllValues());
        assertEquals(OutboxStatus.SENT, o.getStatus());
    }

    // ------------------------------------------------------------------
    // Gửi thất bại (Reward Service không phản hồi) -> FAILED + hẹn retry
    // ------------------------------------------------------------------

    @Test
    void attemptSend_failure_marksFailedWithNextRetry() {
        RewardOutbox o = outbox(OutboxStatus.PENDING, 0);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenThrow(new RuntimeException("Connection refused"));

        outboxService.attemptSend("outbox-1");

        ArgumentCaptor<RewardOutbox> captor = ArgumentCaptor.forClass(RewardOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(OutboxStatus.FAILED, captor.getValue().getStatus());
        assertEquals(1, captor.getValue().getAttempts());
        assertNotNull(captor.getValue().getNextRetryAt());
        assertTrue(captor.getValue().getNextRetryAt().isAfter(Instant.now()));
        assertNotNull(captor.getValue().getLastError());
        verify(historyRepository).save(any());
    }

    // ------------------------------------------------------------------
    // Thất bại lần thứ 5 -> DEAD, không hẹn retry nữa
    // ------------------------------------------------------------------

    @Test
    void attemptSend_fifthFailure_marksDead() {
        RewardOutbox o = outbox(OutboxStatus.FAILED, 4);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenThrow(new RuntimeException("Read timed out"));

        outboxService.attemptSend("outbox-1");

        ArgumentCaptor<RewardOutbox> captor = ArgumentCaptor.forClass(RewardOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(OutboxStatus.DEAD, captor.getValue().getStatus());
        assertEquals(5, captor.getValue().getAttempts());
        assertNull(captor.getValue().getNextRetryAt());
    }

    // ------------------------------------------------------------------
    // Reward Service trả success=false cũng tính là thất bại
    // ------------------------------------------------------------------

    @Test
    void attemptSend_unsuccessfulResponse_marksFailed() {
        RewardOutbox o = outbox(OutboxStatus.PENDING, 0);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        ApiResponse<JsonNode> resp = new ApiResponse<>(false, null, "Quest không tồn tại", Instant.now());
        when(rewardServiceClient.grantReward(anyString(), any())).thenReturn(resp);

        outboxService.attemptSend("outbox-1");

        ArgumentCaptor<RewardOutbox> captor = ArgumentCaptor.forClass(RewardOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(OutboxStatus.FAILED, captor.getValue().getStatus());
    }

    // ------------------------------------------------------------------
    // Retry tay bản ghi DEAD: reset bộ đếm rồi gửi lại
    // ------------------------------------------------------------------

    @Test
    void manualRetry_dead_resetsAttemptsAndSends() {
        RewardOutbox o = outbox(OutboxStatus.DEAD, 5);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenReturn(ApiResponse.ok(null, "Đã trao thưởng"));

        RewardOutbox result = outboxService.manualRetry("outbox-1");

        assertEquals(OutboxStatus.SENT, result.getStatus());
        assertEquals(1, result.getAttempts()); // reset về 0 rồi +1
    }

    // ------------------------------------------------------------------
    // Scheduler: chỉ retry các bản ghi tới hạn
    // ------------------------------------------------------------------

    @Test
    void scheduler_reconcilesLostReplyWithOriginalKey() {
        RewardOutbox row = outbox(OutboxStatus.FAILED, 1);
        when(outboxRepository.findDueForRetry(any())).thenReturn(List.of(row));
        when(rewardServiceClient.grantReward(anyString(), any()))
                .thenThrow(new RuntimeException("Read timed out"))
                .thenReturn(ApiResponse.ok(null, "Đã ghi trước đó"));

        Instant before = Instant.now();
        outboxService.retryDue();
        assertEquals(OutboxStatus.FAILED, row.getStatus());
        assertEquals(2, row.getAttempts());
        assertTrue(!row.getNextRetryAt().isBefore(before.plus(Duration.ofMinutes(5))));

        // Giả lập truy vấn đến hạn ở chu kỳ sau.
        row.setNextRetryAt(Instant.now().minusSeconds(1));
        outboxService.retryDue();
        var keys = ArgumentCaptor.forClass(String.class);
        verify(rewardServiceClient, org.mockito.Mockito.times(2)).grantReward(keys.capture(), any());
        assertEquals(keys.getAllValues().get(0), keys.getAllValues().get(1));
        assertEquals(3, row.getAttempts());
        assertEquals(OutboxStatus.SENT, row.getStatus());
        assertNull(row.getNextRetryAt());
    }

    @Test
    void retryDue_sendsDueRows() {
        RewardOutbox o = outbox(OutboxStatus.FAILED, 1);
        when(outboxRepository.findDueForRetry(any())).thenReturn(List.of(o));
        when(rewardServiceClient.grantReward(anyString(), any())).thenReturn(ApiResponse.ok(null, "Đã trao thưởng"));

        outboxService.retryDue();

        verify(rewardServiceClient).grantReward(anyString(), any());
        assertEquals(OutboxStatus.SENT, o.getStatus());
    }

    @Test
    void retryDue_noDueRows_doesNothing() {
        when(outboxRepository.findDueForRetry(any())).thenReturn(List.of());

        outboxService.retryDue();

        verify(rewardServiceClient, org.mockito.Mockito.never()).grantReward(anyString(), any());
    }

    // ------------------------------------------------------------------
    // attemptSend với bản ghi đã SENT thì bỏ qua
    // ------------------------------------------------------------------

    @Test
    void attemptSend_alreadySent_doesNothing() {
        RewardOutbox o = outbox(OutboxStatus.SENT, 1);
        when(outboxRepository.findById("outbox-1")).thenReturn(Optional.of(o));

        outboxService.attemptSend("outbox-1");

        verify(rewardServiceClient, org.mockito.Mockito.never()).grantReward(anyString(), any());
        verify(outboxRepository, org.mockito.Mockito.never()).save(any());
    }
}
