package com.heritagequest.reward_service.domain;

import static com.heritagequest.reward_service.api.RewardModels.MAX_USER_ID_LENGTH;

import com.heritagequest.reward_service.api.RewardModels.EarnedBadge;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_badges", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_badge", columnNames = {"user_id", "badge_code"})
}, indexes = @Index(name = "ix_badge_transaction", columnList = "reward_transaction_id"))
public class UserBadge {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false, length = MAX_USER_ID_LENGTH)
    private String userId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "badge_code", nullable = false)
    private Badge badge;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reward_transaction_id", nullable = false)
    private RewardTransaction transaction;
    @Column(nullable = false)
    private Instant awardedAt;

    protected UserBadge() {}

    public UserBadge(String userId, Badge badge, RewardTransaction transaction, Instant awardedAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.badge = badge;
        this.transaction = transaction;
        this.awardedAt = awardedAt;
    }

    public String badgeCode() {
        return badge.getCode();
    }

    public EarnedBadge toView() {
        var view = badge.toView();
        return new EarnedBadge(view.code(), view.name(), view.description(), awardedAt);
    }
}
