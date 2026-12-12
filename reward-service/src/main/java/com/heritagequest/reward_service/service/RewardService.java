package com.heritagequest.reward_service.service;

import com.heritagequest.reward_service.api.ApiProblem;
import com.heritagequest.reward_service.api.RewardModels.*;
import com.heritagequest.reward_service.domain.Badge;
import com.heritagequest.reward_service.domain.RewardTransaction;
import com.heritagequest.reward_service.domain.RewardWriteLock;
import com.heritagequest.reward_service.domain.UserBadge;
import com.heritagequest.reward_service.repository.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RewardService {
    private final RewardTransactionRepository transactions;
    private final BadgeRepository badges;
    private final UserBadgeRepository userBadges;
    private final RewardWriteLockRepository writeLocks;

    public RewardService(RewardTransactionRepository transactions, BadgeRepository badges,
                         UserBadgeRepository userBadges, RewardWriteLockRepository writeLocks) {
        this.transactions = transactions;
        this.badges = badges;
        this.userBadges = userBadges;
        this.writeLocks = writeLocks;
    }

    public record GrantResult(boolean created, GrantReceipt receipt) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GrantResult grant(UUID key, GrantRequest request) {
        // Serialize reward writes until points and badges have both been committed.
        lockWrites();
        var previous = transactions.findByIdempotencyKey(key);
        if (previous.isPresent()) {
            var transaction = previous.get();
            if (!transaction.matches(request)) {
                throw new ApiProblem(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                        "This Idempotency-Key was already used for different data.");
            }
            var codes = userBadges.findByTransactionIdOrderByBadgeCodeAsc(transaction.getId()).stream()
                    .map(UserBadge::badgeCode).toList();
            return new GrantResult(false, receipt(transaction, codes));
        }
        if (transactions.existsByCheckInId(request.checkInId())
                || transactions.existsByUserIdAndTourIdAndQuestId(request.userId(), request.tourId(), request.questId())) {
            throw new ApiProblem(HttpStatus.CONFLICT, "REWARD_ALREADY_GRANTED",
                    "This check-in or quest has already been rewarded.");
        }

        var now = Instant.now();
        var transaction = transactions.saveAndFlush(new RewardTransaction(key, request, now));
        var ownedCodes = userBadges.findByUserIdOrderByAwardedAtDescBadgeCodeAsc(request.userId()).stream()
                .map(UserBadge::badgeCode).collect(Collectors.toSet());
        long questCount = transactions.countByUserId(request.userId());
        var awardedCodes = new ArrayList<String>();
        for (var badge : badges.findByActiveTrueOrderByCodeAsc()) {
            if (!ownedCodes.contains(badge.getCode()) && badge.qualifies(questCount, request.isTourCompleted())) {
                userBadges.save(new UserBadge(request.userId(), badge, transaction, now));
                awardedCodes.add(badge.getCode());
            }
        }
        return new GrantResult(true, receipt(transaction, List.copyOf(awardedCodes)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProgressRewardSummary summary(String userId) {
        var earned = userBadges.findByUserIdOrderByAwardedAtDescBadgeCodeAsc(userId).stream()
                .map(UserBadge::toView).toList();
        return new ProgressRewardSummary(userId, transactions.totalPoints(userId), earned);
    }

    @Transactional(readOnly = true)
    public List<RankingEntry> leaderboard(String tourId, int limit) {
        var scores = transactions.tourScores(tourId, PageRequest.of(0, limit));
        var entries = new ArrayList<RankingEntry>();
        long rank = 0;
        long previousPoints = -1;
        for (var score : scores) {
            long points = score.getPoints();
            if (points != previousPoints) {
                rank = entries.size() + 1L;
            }
            entries.add(new RankingEntry(rank, score.getUserId(), points));
            previousPoints = points;
        }
        return entries;
    }

    @Transactional(readOnly = true)
    public List<BadgeView> badgeCatalog() {
        return badges.findAllByOrderByCodeAsc().stream().map(Badge::toView).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BadgeView createBadge(BadgeInput input) {
        lockWrites();
        validateBadgeRule(input);
        if (badges.existsById(input.code())) {
            throw new ApiProblem(HttpStatus.CONFLICT, "BADGE_CODE_EXISTS", "This badge code is already in use.");
        }
        return badges.save(new Badge(input)).toView();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BadgeView updateBadge(String code, BadgeInput input) {
        lockWrites();
        validateBadgeRule(input);
        if (!code.equals(input.code())) {
            throw new ApiProblem(HttpStatus.BAD_REQUEST, "BADGE_CODE_MISMATCH", "The badge code cannot be changed.");
        }
        var badge = badges.findById(code).orElseThrow(
                () -> new ApiProblem(HttpStatus.NOT_FOUND, "BADGE_NOT_FOUND", "Badge not found."));
        badge.update(input);
        return badge.toView();
    }

    private void lockWrites() {
        if (writeLocks.lockForWrite(RewardWriteLock.ID) == null) {
            throw new IllegalStateException("Reward write lock has not been initialized.");
        }
    }

    private void validateBadgeRule(BadgeInput input) {
        if (input.rule() == BadgeRule.TOUR_COMPLETED && input.threshold() != 1) {
            throw new ApiProblem(HttpStatus.BAD_REQUEST, "INVALID_BADGE_THRESHOLD",
                    "A TOUR_COMPLETED badge must have a threshold of 1.");
        }
    }

    private GrantReceipt receipt(RewardTransaction transaction, List<String> codes) {
        return new GrantReceipt(transaction.getId(), transaction.getPoints(), codes);
    }
}
