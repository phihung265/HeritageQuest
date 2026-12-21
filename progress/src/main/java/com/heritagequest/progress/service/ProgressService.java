package com.heritagequest.progress.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.dto.CheckInRequest;
import com.heritagequest.progress.dto.CheckInResponseData;
import com.heritagequest.progress.dto.HistoryDto;
import com.heritagequest.progress.dto.HistoryPageDto;
import com.heritagequest.progress.dto.QuestProgressDto;
import com.heritagequest.progress.dto.RewardGrantRequest;
import com.heritagequest.progress.dto.TourProgressDetailDto;
import com.heritagequest.progress.dto.TourProgressDto;
import com.heritagequest.progress.dto.UnlockedContentDto;
import com.heritagequest.progress.entity.ContentUnlock;
import com.heritagequest.progress.entity.ContentUnlockRule;
import com.heritagequest.progress.entity.ExperienceHistory;
import com.heritagequest.progress.entity.ProcessedCheckin;
import com.heritagequest.progress.entity.QuestProgress;
import com.heritagequest.progress.entity.RewardOutbox;
import com.heritagequest.progress.entity.TourQuestCount;
import com.heritagequest.progress.entity.UserTourProgress;
import com.heritagequest.progress.enums.EventType;
import com.heritagequest.progress.enums.OutboxStatus;
import com.heritagequest.progress.enums.QuestStatus;
import com.heritagequest.progress.enums.RewardType;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Service lõi của Progress Service: xử lý check-in, tính % tour, mở khóa
 * nội dung, ghi lịch sử và tạo yêu cầu trao thưởng (qua outbox).
 *
 * <p>Luồng check-in (transactional, xem docs/diagrams/activity-checkin.puml):
 * validate → kiểm tra idempotency → kiểm tra quest đã COMPLETED chưa (409) →
 * cập nhật QuestProgress + UserTourProgress → áp quy tắc mở khóa → ghi lịch sử →
 * tạo outbox trao thưởng → lưu processed_checkins → trả response theo contract.
 */
@Service
public class ProgressService {

    private static final Logger log = LoggerFactory.getLogger(ProgressService.class);

    private final ProcessedCheckinRepository processedCheckinRepository;
    private final QuestProgressRepository questProgressRepository;
    private final UserTourProgressRepository userTourProgressRepository;
    private final TourQuestCountRepository tourQuestCountRepository;
    private final ContentUnlockRuleRepository contentUnlockRuleRepository;
    private final ContentUnlockRepository contentUnlockRepository;
    private final ExperienceHistoryRepository experienceHistoryRepository;
    private final RewardOutboxRepository rewardOutboxRepository;
    private final ObjectMapper objectMapper;

    public ProgressService(ProcessedCheckinRepository processedCheckinRepository,
                           QuestProgressRepository questProgressRepository,
                           UserTourProgressRepository userTourProgressRepository,
                           TourQuestCountRepository tourQuestCountRepository,
                           ContentUnlockRuleRepository contentUnlockRuleRepository,
                           ContentUnlockRepository contentUnlockRepository,
                           ExperienceHistoryRepository experienceHistoryRepository,
                           RewardOutboxRepository rewardOutboxRepository,
                           ObjectMapper objectMapper) {
        this.processedCheckinRepository = processedCheckinRepository;
        this.questProgressRepository = questProgressRepository;
        this.userTourProgressRepository = userTourProgressRepository;
        this.tourQuestCountRepository = tourQuestCountRepository;
        this.contentUnlockRuleRepository = contentUnlockRuleRepository;
        this.contentUnlockRepository = contentUnlockRepository;
        this.experienceHistoryRepository = experienceHistoryRepository;
        this.rewardOutboxRepository = rewardOutboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Kết quả xử lý check-in: dữ liệu trả về theo contract + danh sách outbox
     * cần gửi ngay + cờ replay (true khi request trùng Idempotency-Key).
     */
    public record CheckInResult(CheckInResponseData data, List<String> outboxIdsToSend, boolean replay) {
    }

    // ------------------------------------------------------------------
    // Check-in
    // ------------------------------------------------------------------

    private static String payload(CheckInRequest request) {
        return request.getPoiId() + "|" + request.getEarnedPoints() + "|" + request.getVerifiedAt().toInstant();
    }

    private static BusinessException conflict() {
        return new BusinessException("CHECKIN_CONFLICT", org.springframework.http.HttpStatus.CONFLICT,
                "Mã check-in hoặc khóa yêu cầu đã được dùng cho dữ liệu khác.");
    }

    @Transactional
    public CheckInResult processCheckIn(CheckInRequest request, String idempotencyKey) {
        // 1. Idempotency: cùng key → trả đúng response đã lưu, KHÔNG xử lý lại.
        Optional<ProcessedCheckin> existing = processedCheckinRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            ProcessedCheckin stored = existing.get();
            if (!stored.getCheckInId().equals(request.getCheckInId())
                    || !request.getUserId().equals(stored.getUserId())
                    || !request.getTourId().equals(stored.getTourId())
                    || !request.getQuestId().equals(stored.getQuestId())
                    || (stored.getRequestPayload() != null && !stored.getRequestPayload().equals(payload(request)))) {
                throw conflict();
            }
            CheckInResponseData replayed = readResponse(stored.getResponseJson());
            return new CheckInResult(replayed, List.of(), true);
        }

        if (processedCheckinRepository.existsById(request.getCheckInId())) throw conflict();

        // 2. Quest đã hoàn thành trước đó (với mã check-in khác) → 409 theo contract.
        Optional<QuestProgress> questOpt = questProgressRepository
                .findByUserIdAndTourIdAndQuestId(request.getUserId(), request.getTourId(), request.getQuestId());
        if (questOpt.isPresent() && questOpt.get().getStatus() == QuestStatus.COMPLETED) {
            throw BusinessException.questAlreadyCompleted(request.getQuestId());
        }

        Instant now = Instant.now();

        // 3. Tiến độ tour: lấy hoặc tạo mới.
        UserTourProgress tourProgress = getOrCreateTourProgress(request.getUserId(), request.getTourId(), now);

        // 4. Đánh dấu quest COMPLETED (chuyển trạng thái một chiều).
        QuestProgress quest = questOpt.orElseGet(() -> {
            QuestProgress q = new QuestProgress();
            q.setUserId(request.getUserId());
            q.setTourId(request.getTourId());
            q.setQuestId(request.getQuestId());
            q.setPoiId(request.getPoiId());
            q.setStatus(QuestStatus.NOT_STARTED);
            return q;
        });
        quest.setStatus(QuestStatus.COMPLETED);
        quest.setEarnedPoints(request.getEarnedPoints());
        quest.setCheckInId(request.getCheckInId());
        quest.setCompletedAt(now);
        questProgressRepository.save(quest);

        // 5. Cập nhật % hoàn thành tour.
        long completed = questProgressRepository.countByUserIdAndTourIdAndStatus(
                request.getUserId(), request.getTourId(), QuestStatus.COMPLETED);
        int total = tourProgress.getTotalQuests();
        BigDecimal percent = computePercent((int) completed, total);
        boolean tourCompleted = total > 0 && completed >= total;
        tourProgress.setCompletedQuests((int) completed);
        tourProgress.setProgressPercent(percent);
        if (tourProgress.getStatus() == TourStatus.NOT_STARTED) {
            tourProgress.setStatus(TourStatus.IN_PROGRESS);
            tourProgress.setStartedAt(now);
        }
        if (tourCompleted) {
            tourProgress.setStatus(TourStatus.COMPLETED);
            tourProgress.setCompletedAt(now);
        }
        userTourProgressRepository.save(tourProgress);

        // 6. Ghi lịch sử check-in.
        addHistory(request.getUserId(), request.getTourId(), request.getQuestId(),
                EventType.CHECKIN_COMPLETED,
                "Hoàn thành nhiệm vụ " + request.getQuestId(),
                "Check-in tại " + request.getPoiId() + " đã được xác thực, nhận "
                        + request.getEarnedPoints() + " điểm.");

        // 7. Áp quy tắc mở khóa nội dung (theo quest, rồi theo tour nếu hoàn thành tour).
        List<String> unlockedIds = new ArrayList<>();
        applyUnlockRules(request.getUserId(), request.getTourId(), request.getQuestId(),
                TriggerType.QUEST_COMPLETED, unlockedIds);
        if (tourCompleted) {
            addHistory(request.getUserId(), request.getTourId(), null,
                    EventType.TOUR_COMPLETED,
                    "Hoàn thành tour " + request.getTourId(),
                    "Đã hoàn thành " + completed + "/" + total + " nhiệm vụ của tour.");
            applyUnlockRules(request.getUserId(), request.getTourId(), null,
                    TriggerType.TOUR_COMPLETED, unlockedIds);
        }

        // 8. Tạo outbox trao thưởng (gửi ngay ở bước sau, ngoài transaction).
        List<String> outboxIds = List.of(createRewardOutbox(request, tourCompleted));

        // 9. Lưu response để replay khi trùng Idempotency-Key.
        CheckInResponseData data = new CheckInResponseData(percent, QuestStatus.COMPLETED.name(),
                unlockedIds, tourCompleted);
        ProcessedCheckin processed = new ProcessedCheckin();
        processed.setCheckInId(request.getCheckInId());
        processed.setIdempotencyKey(idempotencyKey);
        processed.setUserId(request.getUserId());
        processed.setTourId(request.getTourId());
        processed.setQuestId(request.getQuestId());
        processed.setRequestPayload(payload(request));
        processed.setResponseJson(writeResponse(data));
        processedCheckinRepository.save(processed);

        log.info("Check-in {} đã ghi nhận: user={} tour={} quest={} percent={} tourCompleted={}",
                request.getCheckInId(), request.getUserId(), request.getTourId(),
                request.getQuestId(), percent, tourCompleted);
        return new CheckInResult(data, outboxIds, false);
    }

    // ------------------------------------------------------------------
    // Tính phần trăm
    // ------------------------------------------------------------------

    /**
     * Phần trăm hoàn thành tour, làm tròn 1 chữ số thập phân.
     * Nếu tổng số quest chưa biết (total = 0) thì trả 0 và tour không bao giờ
     * tự hoàn thành — xem README.
     */
    public static BigDecimal computePercent(int completed, int total) {
        if (total <= 0 || completed <= 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        if (completed >= total) {
            return BigDecimal.valueOf(100).setScale(1);
        }
        return BigDecimal.valueOf(completed)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------
    // API public (Tourist)
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<TourProgressDto> getUserTours(String userId) {
        return userTourProgressRepository.findByUserId(userId).stream()
                .map(this::toTourProgressDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TourProgressDetailDto getTourDetail(String userId, String tourId) {
        UserTourProgress progress = userTourProgressRepository.findByUserIdAndTourId(userId, tourId)
                .orElseThrow(() -> BusinessException.notFound(
                        "Chưa có tiến độ nào cho tour " + tourId + " của người dùng này."));
        List<QuestProgressDto> quests = questProgressRepository.findByUserIdAndTourId(userId, tourId).stream()
                .map(q -> new QuestProgressDto(q.getQuestId(), q.getPoiId(), q.getStatus().name(),
                        q.getEarnedPoints(), q.getCompletedAt()))
                .toList();
        return new TourProgressDetailDto(toTourProgressDto(progress), quests);
    }

    @Transactional(readOnly = true)
    public List<UnlockedContentDto> getUnlockedContent(String userId, String tourId) {
        List<ContentUnlock> unlocks = (tourId == null || tourId.isBlank())
                ? contentUnlockRepository.findByUserIdOrderByUnlockedAtDesc(userId)
                : contentUnlockRepository.findByUserIdAndTourIdOrderByUnlockedAtAsc(userId, tourId);
        return unlocks.stream()
                .map(u -> new UnlockedContentDto(u.getContentId(), u.getTourId(), u.getQuestId(),
                        u.getSource().name(), u.getUnlockedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public HistoryPageDto getHistory(String userId, String tourId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ExperienceHistory> result = (tourId == null || tourId.isBlank())
                ? experienceHistoryRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                : experienceHistoryRepository.findByUserIdAndTourIdOrderByCreatedAtDesc(userId, tourId, pageable);
        List<HistoryDto> items = result.getContent().stream()
                .map(h -> new HistoryDto(h.getEventType().name(), h.getTitle(), h.getDetail(),
                        h.getTourId(), h.getQuestId(), h.getCreatedAt()))
                .toList();
        return new HistoryPageDto(items, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    // ------------------------------------------------------------------
    // Cấu hình số lượng quest của tour (Tour Service gọi khi quest thay đổi)
    // ------------------------------------------------------------------

    @Transactional
    public void defineTour(String tourId, int revision, Map<String,String> content) {
        TourQuestCount count = tourQuestCountRepository.lockDefinition(tourId).orElseGet(TourQuestCount::new);
        Integer saved = count.getDefinitionRevision();
        if (saved != null && saved >= revision) {
            if (saved == revision && count.getTotalQuests() == content.size()) {
                // POI content can change between two manual attempts on the same draft.
                var rules = contentUnlockRuleRepository.findByTourIdAndTriggerType(tourId, TriggerType.QUEST_COMPLETED);
                var expected = new HashMap<>(content);
                expected.values().removeIf(Objects::isNull);
                var actual = new HashMap<String,String>();
                for (var rule : rules) actual.put(rule.getQuestId(), rule.getContentId());
                if (rules.size() == expected.size() && actual.equals(expected)) return;
            }
            throw new BusinessException("STALE_DEFINITION", org.springframework.http.HttpStatus.CONFLICT,
                    "Phiên bản cấu hình hành trình không khớp.");
        }
        if (!userTourProgressRepository.findByTourId(tourId).isEmpty())
            throw new BusinessException("TOUR_IN_USE", org.springframework.http.HttpStatus.CONFLICT,
                    "Hành trình đã có tiến độ.");
        count.setTourId(tourId);
        count.setTotalQuests(content.size());
        count.setDefinitionRevision(revision);
        tourQuestCountRepository.save(count);
        // Only a newer draft can replace the rules. The count and all rules commit together.
        contentUnlockRuleRepository.deleteByTourId(tourId);
        content.forEach((questId,contentId) -> {
            if (contentId == null) return;
            ContentUnlockRule rule = new ContentUnlockRule();
            rule.setTourId(tourId);
            rule.setQuestId(questId);
            rule.setContentId(contentId);
            rule.setTriggerType(TriggerType.QUEST_COMPLETED);
            contentUnlockRuleRepository.save(rule);
        });
    }

    @Transactional
    public int setQuestCount(String tourId, int totalQuests) {
        // Serialize both writers. A count-only update cannot replace a published definition.
        TourQuestCount count = tourQuestCountRepository.lockDefinition(tourId)
                .orElseGet(() -> {
                    TourQuestCount c = new TourQuestCount();
                    c.setTourId(tourId);
                    return c;
                });
        if (count.getDefinitionRevision() != null) {
            if (count.getTotalQuests() == totalQuests) return totalQuests;
            throw new BusinessException("VERSIONED_DEFINITION", org.springframework.http.HttpStatus.CONFLICT,
                    "Hành trình có phiên bản. Hãy đồng bộ đầy đủ định nghĩa hành trình.");
        }
        count.setTotalQuests(totalQuests);
        tourQuestCountRepository.save(count);

        // Tính lại % cho các user đã có tiến độ ở tour này.
        for (UserTourProgress progress : userTourProgressRepository.findByTourId(tourId)) {
            progress.setTotalQuests(totalQuests);
            progress.setProgressPercent(computePercent(progress.getCompletedQuests(), totalQuests));
            if (totalQuests > 0 && progress.getCompletedQuests() >= totalQuests
                    && progress.getStatus() != TourStatus.COMPLETED) {
                progress.setStatus(TourStatus.COMPLETED);
                if (progress.getCompletedAt() == null) {
                    progress.setCompletedAt(Instant.now());
                }
            }
            userTourProgressRepository.save(progress);
        }
        log.info("Đã cập nhật tổng số quest của tour {} = {}", tourId, totalQuests);
        return totalQuests;
    }

    // ------------------------------------------------------------------
    // Hàm phụ trợ (private)
    // ------------------------------------------------------------------

    private UserTourProgress getOrCreateTourProgress(String userId, String tourId, Instant now) {
        return userTourProgressRepository.findByUserIdAndTourId(userId, tourId)
                .orElseGet(() -> {
                    UserTourProgress p = new UserTourProgress();
                    p.setUserId(userId);
                    p.setTourId(tourId);
                    int total = tourQuestCountRepository.findById(tourId)
                            .map(TourQuestCount::getTotalQuests)
                            .orElse(0);
                    p.setTotalQuests(total);
                    p.setCompletedQuests(0);
                    p.setProgressPercent(BigDecimal.ZERO.setScale(1));
                    p.setStatus(TourStatus.NOT_STARTED);
                    return p;
                });
    }

    /**
     * Áp các quy tắc mở khóa cho một trigger. Mỗi content chỉ mở khóa 1 lần
     * cho mỗi user (kiểm tra exists trước khi insert).
     */
    private void applyUnlockRules(String userId, String tourId, String questId,
                                  TriggerType triggerType, List<String> unlockedIds) {
        List<ContentUnlockRule> rules = triggerType == TriggerType.QUEST_COMPLETED
                ? contentUnlockRuleRepository.findByTourIdAndQuestIdAndTriggerType(tourId, questId, triggerType)
                : contentUnlockRuleRepository.findByTourIdAndTriggerType(tourId, triggerType);
        for (ContentUnlockRule rule : rules) {
            if (triggerType == TriggerType.TOUR_COMPLETED && rule.getQuestId() != null) {
                continue; // quy tắc tour không được gắn quest cụ thể
            }
            if (contentUnlockRepository.existsByUserIdAndContentId(userId, rule.getContentId())) {
                continue; // đã mở khóa trước đó
            }
            ContentUnlock unlock = new ContentUnlock();
            unlock.setUserId(userId);
            unlock.setTourId(tourId);
            unlock.setQuestId(questId);
            unlock.setContentId(rule.getContentId());
            unlock.setSource(triggerType);
            contentUnlockRepository.save(unlock);
            unlockedIds.add(rule.getContentId());
            addHistory(userId, tourId, questId, EventType.CONTENT_UNLOCKED,
                    "Mở khóa nội dung mới: " + rule.getContentId(),
                    "Nội dung được mở khóa nhờ "
                            + (triggerType == TriggerType.QUEST_COMPLETED
                            ? "hoàn thành nhiệm vụ " + questId
                            : "hoàn thành toàn bộ tour") + ".");
            log.info("Đã mở khóa content {} cho user {} (trigger {})", rule.getContentId(), userId, triggerType);
        }
    }

    private String createRewardOutbox(CheckInRequest request, boolean tourCompleted) {
        int points = request.getEarnedPoints();
        RewardGrantRequest grant = new RewardGrantRequest(request.getUserId(), request.getTourId(),
                request.getQuestId(), request.getCheckInId(), points, tourCompleted);
        var payload = new RewardGrantRequest.Queued(UUID.randomUUID().toString(), grant);
        RewardOutbox outbox = new RewardOutbox();
        outbox.setUserId(request.getUserId());
        outbox.setTourId(request.getTourId());
        outbox.setQuestId(request.getQuestId());
        outbox.setRewardType(tourCompleted ? RewardType.TOUR : RewardType.QUEST);
        outbox.setPoints(points);
        try {
            outbox.setPayloadJson(objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không serialize được payload trao thưởng", e);
        }
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setAttempts(0);
        // Để controller gửi ngay sau commit. Nếu tiến trình dừng giữa chừng,
        // scheduler nhận việc sau 30 giây, dài hơn timeout kết nối và đọc.
        outbox.setNextRetryAt(Instant.now().plusSeconds(30));
        RewardOutbox saved = rewardOutboxRepository.save(outbox);
        addHistory(request.getUserId(), request.getTourId(), request.getQuestId(),
                EventType.REWARD_REQUESTED,
                "Đã tạo yêu cầu trao thưởng (" + outbox.getRewardType().name() + ")",
                "Yêu cầu trao " + points + " điểm đang chờ gửi sang Reward Service.");
        return saved.getId();
    }

    private void addHistory(String userId, String tourId, String questId,
                            EventType eventType, String title, String detail) {
        ExperienceHistory history = new ExperienceHistory();
        history.setUserId(userId);
        history.setTourId(tourId);
        history.setQuestId(questId);
        history.setEventType(eventType);
        history.setTitle(title);
        history.setDetail(detail);
        experienceHistoryRepository.save(history);
    }

    private TourProgressDto toTourProgressDto(UserTourProgress p) {
        return new TourProgressDto(p.getTourId(), p.getTotalQuests(), p.getCompletedQuests(),
                p.getProgressPercent(), p.getStatus().name(), p.getStartedAt(), p.getCompletedAt());
    }

    private String writeResponse(CheckInResponseData data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không serialize được response check-in", e);
        }
    }

    private CheckInResponseData readResponse(String json) {
        try {
            return objectMapper.readValue(json, CheckInResponseData.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không đọc được response check-in đã lưu", e);
        }
    }
}
