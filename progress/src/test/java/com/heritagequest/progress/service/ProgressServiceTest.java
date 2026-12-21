package com.heritagequest.progress.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.dto.CheckInRequest;
import com.heritagequest.progress.dto.CheckInResponseData;
import com.heritagequest.progress.entity.ContentUnlockRule;
import com.heritagequest.progress.entity.ProcessedCheckin;
import com.heritagequest.progress.entity.QuestProgress;
import com.heritagequest.progress.entity.RewardOutbox;
import com.heritagequest.progress.entity.TourQuestCount;
import com.heritagequest.progress.entity.UserTourProgress;
import com.heritagequest.progress.enums.QuestStatus;
import com.heritagequest.progress.enums.TourStatus;
import com.heritagequest.progress.enums.TriggerType;
import com.heritagequest.progress.repository.ContentUnlockRepository;
import com.heritagequest.progress.repository.ContentUnlockRuleRepository;
import com.heritagequest.progress.repository.ExperienceHistoryRepository;
import com.heritagequest.progress.repository.ProcessedCheckinRepository;
import com.heritagequest.progress.repository.QuestProgressRepository;
import com.heritagequest.progress.repository.RewardOutboxRepository;
import com.heritagequest.progress.repository.TourQuestCountRepository;
import com.heritagequest.progress.repository.UserTourProgressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test cho luồng check-in — phần quan trọng nhất của Progress Service.
 * Dùng Mockito, không cần database thật.
 */
@ExtendWith(MockitoExtension.class)
class ProgressServiceTest {

    @Mock
    private ProcessedCheckinRepository processedCheckinRepository;
    @Mock
    private QuestProgressRepository questProgressRepository;
    @Mock
    private UserTourProgressRepository userTourProgressRepository;
    @Mock
    private TourQuestCountRepository tourQuestCountRepository;
    @Mock
    private ContentUnlockRuleRepository contentUnlockRuleRepository;
    @Mock
    private ContentUnlockRepository contentUnlockRepository;
    @Mock
    private ExperienceHistoryRepository experienceHistoryRepository;
    @Mock
    private RewardOutboxRepository rewardOutboxRepository;

    private ProgressService progressService;

    @BeforeEach
    void setUp() {
        progressService = new ProgressService(
                processedCheckinRepository,
                questProgressRepository,
                userTourProgressRepository,
                tourQuestCountRepository,
                contentUnlockRuleRepository,
                contentUnlockRepository,
                experienceHistoryRepository,
                rewardOutboxRepository,
                new ObjectMapper());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private CheckInRequest request(String checkInId, String questId, int points) {
        CheckInRequest req = new CheckInRequest();
        req.setCheckInId(checkInId);
        req.setUserId("usr-888");
        req.setTourId("tour-101");
        req.setQuestId(questId);
        req.setPoiId("poi-001");
        req.setVerifiedAt(OffsetDateTime.now());
        req.setEarnedPoints(points);
        return req;
    }

    private TourQuestCount count(int total) {
        TourQuestCount c = new TourQuestCount();
        c.setTourId("tour-101");
        c.setTotalQuests(total);
        return c;
    }

    private ContentUnlockRule rule(String questId, String contentId, TriggerType trigger) {
        ContentUnlockRule r = new ContentUnlockRule();
        r.setTourId("tour-101");
        r.setQuestId(questId);
        r.setContentId(contentId);
        r.setTriggerType(trigger);
        return r;
    }

    /** Stub save() của outbox để trả về entity có id (service dùng id này). */
    private void stubOutboxSave() {
        when(rewardOutboxRepository.save(any(RewardOutbox.class))).thenAnswer(inv -> {
            RewardOutbox o = inv.getArgument(0);
            o.setId("outbox-" + o.getRewardType().name());
            return o;
        });
    }

    // ------------------------------------------------------------------
    // 1. Check-in mới: cập nhật tiến độ + mở khóa + tạo outbox
    // ------------------------------------------------------------------

    @Test
    void processCheckIn_newQuest_updatesProgressUnlocksAndCreatesOutbox() {
        when(processedCheckinRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(questProgressRepository.findByUserIdAndTourIdAndQuestId("usr-888", "tour-101", "quest-201"))
                .thenReturn(Optional.empty());
        when(userTourProgressRepository.findByUserIdAndTourId("usr-888", "tour-101"))
                .thenReturn(Optional.empty());
        when(tourQuestCountRepository.findById("tour-101")).thenReturn(Optional.of(count(4)));
        when(questProgressRepository.countByUserIdAndTourIdAndStatus("usr-888", "tour-101", QuestStatus.COMPLETED))
                .thenReturn(1L);
        when(contentUnlockRuleRepository.findByTourIdAndQuestIdAndTriggerType("tour-101", "quest-201", TriggerType.QUEST_COMPLETED))
                .thenReturn(List.of(rule("quest-201", "cnt-001-secret-audio", TriggerType.QUEST_COMPLETED)));
        when(contentUnlockRepository.existsByUserIdAndContentId("usr-888", "cnt-001-secret-audio"))
                .thenReturn(false);
        stubOutboxSave();

        ProgressService.CheckInResult result = progressService.processCheckIn(request("chk-1001", "quest-201", 50), "key-1");

        assertFalse(result.replay());
        CheckInResponseData data = result.data();
        assertEquals(0, BigDecimal.valueOf(25.0).compareTo(data.getTourProgressPercent()));
        assertEquals("COMPLETED", data.getQuestStatus());
        assertEquals(List.of("cnt-001-secret-audio"), data.getUnlockedContentIds());
        assertFalse(data.isTourCompleted());
        assertEquals(1, result.outboxIdsToSend().size());

        // Quest được lưu với trạng thái COMPLETED + điểm.
        ArgumentCaptor<QuestProgress> questCaptor = ArgumentCaptor.forClass(QuestProgress.class);
        verify(questProgressRepository).save(questCaptor.capture());
        assertEquals(QuestStatus.COMPLETED, questCaptor.getValue().getStatus());
        assertEquals(50, questCaptor.getValue().getEarnedPoints());
        assertEquals("chk-1001", questCaptor.getValue().getCheckInId());

        // Response đã lưu vào bảng idempotency để replay.
        verify(processedCheckinRepository).save(any(ProcessedCheckin.class));
    }

    // ------------------------------------------------------------------
    // 2. Trùng Idempotency-Key: trả response cũ, không xử lý lại
    // ------------------------------------------------------------------

    @Test
    void processCheckIn_duplicateIdempotencyKey_returnsStoredResponseWithoutReprocessing() {
        ProcessedCheckin stored = new ProcessedCheckin();
        stored.setCheckInId("chk-9999");
        stored.setIdempotencyKey("key-dup");
        stored.setUserId("usr-888");
        stored.setTourId("tour-101");
        stored.setQuestId("quest-201");
        stored.setResponseJson("{\"tourProgressPercent\":25.0,\"questStatus\":\"COMPLETED\","
                + "\"unlockedContentIds\":[\"cnt-001-secret-audio\"],\"isTourCompleted\":false}");
        when(processedCheckinRepository.findByIdempotencyKey("key-dup")).thenReturn(Optional.of(stored));

        ProgressService.CheckInResult result = progressService.processCheckIn(
                request("chk-9999", "quest-201", 50), "key-dup");

        assertTrue(result.replay());
        assertThrows(BusinessException.class, () -> progressService.processCheckIn(
                request("chk-other", "quest-201", 50), "key-dup"));
        stored.setRequestPayload("poi-001|50|2026-12-01T00:00:00Z");
        assertThrows(BusinessException.class, () -> progressService.processCheckIn(
                request("chk-9999", "quest-201", 500), "key-dup"));
        assertEquals(0, BigDecimal.valueOf(25.0).compareTo(result.data().getTourProgressPercent()));
        assertEquals(List.of("cnt-001-secret-audio"), result.data().getUnlockedContentIds());
        assertTrue(result.outboxIdsToSend().isEmpty());

        // Không chạm tới quest/tour/outbox khi replay.
        verify(questProgressRepository, never()).save(any());
        verify(userTourProgressRepository, never()).save(any());
        verify(rewardOutboxRepository, never()).save(any());
    }

    // ------------------------------------------------------------------
    // 3. Quest đã COMPLETED với mã check-in khác → 409
    // ------------------------------------------------------------------

    @Test
    void processCheckIn_alreadyCompletedQuest_throws409() {
        when(processedCheckinRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        QuestProgress done = new QuestProgress();
        done.setStatus(QuestStatus.COMPLETED);
        done.setCheckInId("chk-khac");
        when(questProgressRepository.findByUserIdAndTourIdAndQuestId("usr-888", "tour-101", "quest-201"))
                .thenReturn(Optional.of(done));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> progressService.processCheckIn(request("chk-1002", "quest-201", 50), "key-2"));

        assertEquals("QUEST_ALREADY_COMPLETED", ex.getCode());
        assertEquals(HttpStatus.CONFLICT, ex.getHttpStatus());
        verify(questProgressRepository, never()).save(any());
    }

    // ------------------------------------------------------------------
    // 4. Hoàn thành tour: mở khóa theo tour + tạo một yêu cầu trao thưởng
    // ------------------------------------------------------------------

    @Test
    void processCheckIn_zeroPointFinalQuest_unlocksTourContentAndCreatesOneGrant() throws Exception {
        when(processedCheckinRepository.findByIdempotencyKey("key-3")).thenReturn(Optional.empty());
        when(questProgressRepository.findByUserIdAndTourIdAndQuestId("usr-888", "tour-101", "quest-204"))
                .thenReturn(Optional.empty());
        UserTourProgress existing = new UserTourProgress();
        existing.setUserId("usr-888");
        existing.setTourId("tour-101");
        existing.setTotalQuests(2);
        existing.setCompletedQuests(1);
        existing.setStatus(TourStatus.IN_PROGRESS);
        when(userTourProgressRepository.findByUserIdAndTourId("usr-888", "tour-101"))
                .thenReturn(Optional.of(existing));
        when(questProgressRepository.countByUserIdAndTourIdAndStatus("usr-888", "tour-101", QuestStatus.COMPLETED))
                .thenReturn(2L);
        when(contentUnlockRuleRepository.findByTourIdAndQuestIdAndTriggerType("tour-101", "quest-204", TriggerType.QUEST_COMPLETED))
                .thenReturn(List.of(rule("quest-204", "cnt-004-audio-khu-thai-hoc", TriggerType.QUEST_COMPLETED)));
        when(contentUnlockRuleRepository.findByTourIdAndTriggerType("tour-101", TriggerType.TOUR_COMPLETED))
                .thenReturn(List.of(rule(null, "cnt-101-chung-nhan-van-mieu", TriggerType.TOUR_COMPLETED)));
        when(contentUnlockRepository.existsByUserIdAndContentId(anyString(), anyString())).thenReturn(false);
        stubOutboxSave();

        ProgressService.CheckInResult result = progressService.processCheckIn(request("chk-1003", "quest-204", 0), "key-3");

        assertTrue(result.data().isTourCompleted());
        assertEquals(0, BigDecimal.valueOf(100.0).compareTo(result.data().getTourProgressPercent()));
        assertEquals(List.of("cnt-004-audio-khu-thai-hoc", "cnt-101-chung-nhan-van-mieu"),
                result.data().getUnlockedContentIds());
        assertEquals(1, result.outboxIdsToSend().size());
        var outbox = ArgumentCaptor.forClass(RewardOutbox.class);
        verify(rewardOutboxRepository).save(outbox.capture());
        assertTrue(outbox.getValue().getNextRetryAt().isAfter(java.time.Instant.now()));
        var queued = new ObjectMapper().readTree(outbox.getValue().getPayloadJson());
        assertEquals(4, java.util.UUID.fromString(queued.required("idempotencyKey").asText()).version());
        assertTrue(queued.required("grant").required("isTourCompleted").asBoolean());
        assertEquals(0, queued.required("grant").required("earnedPoints").asInt());

        ArgumentCaptor<UserTourProgress> tourCaptor = ArgumentCaptor.forClass(UserTourProgress.class);
        verify(userTourProgressRepository).save(tourCaptor.capture());
        assertEquals(TourStatus.COMPLETED, tourCaptor.getValue().getStatus());
        assertEquals(2, tourCaptor.getValue().getCompletedQuests());
    }

    // ------------------------------------------------------------------
    // 5. Tính phần trăm
    // ------------------------------------------------------------------

    @Test
    void computePercent_oneThird_is33point3() {
        assertEquals(0, BigDecimal.valueOf(33.3).compareTo(ProgressService.computePercent(1, 3)));
    }

    @Test
    void computePercent_twoThirds_is66point7() {
        assertEquals(0, BigDecimal.valueOf(66.7).compareTo(ProgressService.computePercent(2, 3)));
    }

    @Test
    void computePercent_unknownTotal_isZero() {
        assertEquals(0, BigDecimal.ZERO.setScale(1).compareTo(ProgressService.computePercent(0, 0)));
        assertEquals(0, BigDecimal.ZERO.setScale(1).compareTo(ProgressService.computePercent(1, 0)));
    }

    @Test
    void computePercent_allCompleted_is100() {
        assertEquals(0, BigDecimal.valueOf(100.0).compareTo(ProgressService.computePercent(4, 4)));
    }

    // ------------------------------------------------------------------
    // 6. Nội dung đã mở khóa trước đó thì không mở lại
    // ------------------------------------------------------------------

    @Test
    void processCheckIn_alreadyUnlockedContent_notUnlockedAgain() {
        when(processedCheckinRepository.findByIdempotencyKey("key-4")).thenReturn(Optional.empty());
        when(questProgressRepository.findByUserIdAndTourIdAndQuestId("usr-888", "tour-101", "quest-201"))
                .thenReturn(Optional.empty());
        when(userTourProgressRepository.findByUserIdAndTourId("usr-888", "tour-101"))
                .thenReturn(Optional.empty());
        when(tourQuestCountRepository.findById("tour-101")).thenReturn(Optional.of(count(4)));
        when(questProgressRepository.countByUserIdAndTourIdAndStatus("usr-888", "tour-101", QuestStatus.COMPLETED))
                .thenReturn(1L);
        when(contentUnlockRuleRepository.findByTourIdAndQuestIdAndTriggerType("tour-101", "quest-201", TriggerType.QUEST_COMPLETED))
                .thenReturn(List.of(rule("quest-201", "cnt-001-secret-audio", TriggerType.QUEST_COMPLETED)));
        when(contentUnlockRepository.existsByUserIdAndContentId("usr-888", "cnt-001-secret-audio"))
                .thenReturn(true); // đã mở khóa rồi
        stubOutboxSave();

        ProgressService.CheckInResult result = progressService.processCheckIn(request("chk-1004", "quest-201", 50), "key-4");

        assertTrue(result.data().getUnlockedContentIds().isEmpty());
        verify(contentUnlockRepository, never()).save(any());
    }
    @Test
    void countOnlyUpdateCannotInvalidatePublishedTourOrChangeProgress() {
        TourQuestCount saved = new TourQuestCount();
        saved.setDefinitionRevision(1);
        saved.setTotalQuests(2);
        when(tourQuestCountRepository.lockDefinition("trip")).thenReturn(Optional.of(saved));

        assertEquals(2, progressService.setQuestCount("trip", 2));
        BusinessException error = assertThrows(BusinessException.class,
                () -> progressService.setQuestCount("trip", 7));
        assertEquals("VERSIONED_DEFINITION", error.getCode());
        assertEquals(2, saved.getTotalQuests());
        verify(tourQuestCountRepository, never()).save(any());
        org.mockito.Mockito.verifyNoInteractions(userTourProgressRepository, contentUnlockRuleRepository);
    }

    @Test
    void countOnlyUpdateStillWorksForUnversionedTours() {
        TourQuestCount saved = new TourQuestCount();
        when(tourQuestCountRepository.lockDefinition("legacy")).thenReturn(Optional.of(saved));
        assertEquals(3, progressService.setQuestCount("legacy", 3));
        assertEquals(3, saved.getTotalQuests());
        verify(tourQuestCountRepository).save(saved);
    }

    @Test
    void samePublicationAfterLostResponseDoesNotRewriteRules() {
        TourQuestCount saved = new TourQuestCount();
        saved.setDefinitionRevision(2);
        saved.setTotalQuests(1);
        when(tourQuestCountRepository.lockDefinition("tour")).thenReturn(Optional.of(saved));

        ContentUnlockRule rule = new ContentUnlockRule();
        rule.setQuestId("q");
        rule.setContentId("c");
        when(contentUnlockRuleRepository.findByTourIdAndTriggerType("tour", TriggerType.QUEST_COMPLETED))
                .thenReturn(List.of(rule));
        progressService.defineTour("tour", 2, java.util.Map.of("q", "c"));
        verify(tourQuestCountRepository, never()).save(any());
        verify(contentUnlockRuleRepository, never()).deleteByTourId(anyString());
        verify(contentUnlockRuleRepository, never()).save(any());
    }

    @Test
    void matchingVersionButDifferentContentCannotBeAcknowledged() {
        TourQuestCount saved = new TourQuestCount();
        saved.setDefinitionRevision(2);
        saved.setTotalQuests(1);
        when(tourQuestCountRepository.lockDefinition("tour")).thenReturn(Optional.of(saved));
        assertThrows(BusinessException.class, () -> progressService.defineTour("tour", 2, java.util.Map.of("q", "new")));
        verify(contentUnlockRuleRepository, never()).deleteByTourId(anyString());
    }

    @Test
    void latePublicationCannotOverwriteNewerRevision() {
        TourQuestCount saved = new TourQuestCount();
        saved.setDefinitionRevision(3);
        when(tourQuestCountRepository.lockDefinition("tour")).thenReturn(Optional.of(saved));

        BusinessException error = assertThrows(BusinessException.class,
                () -> progressService.defineTour("tour", 2, java.util.Map.of("q", "c")));
        assertEquals("STALE_DEFINITION", error.getCode());
        verify(tourQuestCountRepository, never()).save(any());
        org.mockito.Mockito.verifyNoInteractions(contentUnlockRuleRepository);
    }

    @Test
    void newerDraftReplacesRulesAndStoresItsVersion() {
        TourQuestCount saved = new TourQuestCount();
        saved.setDefinitionRevision(1);
        when(tourQuestCountRepository.lockDefinition("tour")).thenReturn(Optional.of(saved));
        progressService.defineTour("tour", 2, java.util.Map.of("q", "c"));

        assertEquals(2, saved.getDefinitionRevision());
        assertEquals(1, saved.getTotalQuests());
        verify(tourQuestCountRepository).save(saved);
        verify(contentUnlockRuleRepository).deleteByTourId("tour");
        verify(contentUnlockRuleRepository).save(any(ContentUnlockRule.class));
    }
}
