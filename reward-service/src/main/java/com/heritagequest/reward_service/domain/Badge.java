package com.heritagequest.reward_service.domain;

import com.heritagequest.reward_service.api.RewardModels.BadgeInput;
import com.heritagequest.reward_service.api.RewardModels.BadgeRule;
import com.heritagequest.reward_service.api.RewardModels.BadgeView;
import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "badges")
public class Badge {
    @Id
    @Column(length = 40)
    private String code;
    @Nationalized
    @Column(nullable = false, length = 100)
    private String name;
    @Nationalized
    @Column(nullable = false, length = 500)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BadgeRule rule;
    @Column(nullable = false)
    private int threshold;
    @Column(nullable = false)
    private boolean active;

    protected Badge() {}

    public Badge(BadgeInput input) {
        this.code = input.code();
        update(input);
    }

    public void update(BadgeInput input) {
        name = input.name();
        description = input.description();
        rule = input.rule();
        threshold = input.threshold();
        active = input.active();
    }

    public boolean qualifies(long questCount, boolean tourCompleted) {
        return switch (rule) {
            case QUEST_COUNT -> questCount >= threshold;
            case TOUR_COMPLETED -> tourCompleted;
        };
    }

    public String getCode() { return code; }

    public BadgeView toView() {
        return new BadgeView(code, name, description, rule, threshold, active);
    }
}
