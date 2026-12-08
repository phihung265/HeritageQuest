package com.heritagequest.reward_service.config;

import com.heritagequest.reward_service.api.RewardModels.BadgeInput;
import com.heritagequest.reward_service.api.RewardModels.BadgeRule;
import com.heritagequest.reward_service.domain.Badge;
import com.heritagequest.reward_service.domain.RewardWriteLock;
import com.heritagequest.reward_service.repository.BadgeRepository;
import com.heritagequest.reward_service.repository.RewardWriteLockRepository;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RewardSeed implements ApplicationRunner {
    private final RewardWriteLockRepository locks;
    private final BadgeRepository badges;

    public RewardSeed(RewardWriteLockRepository locks, BadgeRepository badges) {
        this.locks = locks;
        this.badges = badges;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!locks.existsById(RewardWriteLock.ID)) {
            locks.saveAndFlush(new RewardWriteLock(RewardWriteLock.ID));
        }
        for (var input : List.of(
                new BadgeInput("FIRST_DISCOVERY", "First Discovery",
                        "Complete your first quest.", BadgeRule.QUEST_COUNT, 1, true),
                new BadgeInput("HERITAGE_EXPLORER", "Heritage Explorer",
                        "Complete three quests.", BadgeRule.QUEST_COUNT, 3, true),
                new BadgeInput("MASTER_EXPLORER", "Master Explorer",
                        "Complete a tour.", BadgeRule.TOUR_COMPLETED, 1, true))) {
            if (!badges.existsById(input.code())) {
                badges.save(new Badge(input));
            }
        }
    }
}
