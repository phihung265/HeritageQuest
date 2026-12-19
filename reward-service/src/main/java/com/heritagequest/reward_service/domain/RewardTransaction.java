package com.heritagequest.reward_service.domain;

import static com.heritagequest.reward_service.api.RewardModels.MAX_TOUR_QUEST_ID_LENGTH;
import static com.heritagequest.reward_service.api.RewardModels.MAX_USER_ID_LENGTH;

import com.heritagequest.reward_service.api.RewardModels.GrantRequest;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reward_transactions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reward_key", columnNames = "idempotency_key"),
        @UniqueConstraint(name = "uk_reward_checkin", columnNames = "check_in_id"),
        @UniqueConstraint(name = "uk_reward_quest", columnNames = {"user_id", "tour_id", "quest_id"})
}, indexes = {
        @Index(name = "ix_reward_tour_user", columnList = "tour_id,user_id"),
        @Index(name = "ix_reward_user", columnList = "user_id")
})
public class RewardTransaction {
    @Id
    private UUID id;
    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey;
    @Column(name = "check_in_id", nullable = false, length = 100)
    private String checkInId;
    @Column(name = "user_id", nullable = false, length = MAX_USER_ID_LENGTH)
    private String userId;
    @Column(name = "tour_id", nullable = false, length = MAX_TOUR_QUEST_ID_LENGTH)
    private String tourId;
    @Column(name = "quest_id", nullable = false, length = MAX_TOUR_QUEST_ID_LENGTH)
    private String questId;
    @Column(nullable = false)
    private int points;
    @Column(nullable = false)
    private boolean tourCompleted;
    @Column(nullable = false)
    private Instant awardedAt;

    protected RewardTransaction() {}

    public RewardTransaction(UUID key, GrantRequest request, Instant awardedAt) {
        this.id = UUID.randomUUID();
        this.idempotencyKey = key;
        this.checkInId = request.checkInId();
        this.userId = request.userId();
        this.tourId = request.tourId();
        this.questId = request.questId();
        this.points = request.earnedPoints();
        this.tourCompleted = request.isTourCompleted();
        this.awardedAt = awardedAt;
    }

    public boolean matches(GrantRequest request) {
        return checkInId.equals(request.checkInId()) && userId.equals(request.userId())
                && tourId.equals(request.tourId()) && questId.equals(request.questId())
                && points == request.earnedPoints() && tourCompleted == request.isTourCompleted();
    }

    public UUID getId() { return id; }
    public int getPoints() { return points; }
}
