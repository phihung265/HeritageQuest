package com.heritagequest.reward_service;

import com.heritagequest.reward_service.api.RewardModels.BadgeInput;
import com.heritagequest.reward_service.api.RewardModels.BadgeRule;
import com.heritagequest.reward_service.domain.Badge;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BadgeRuleTests {
    @Test
    void checksQuestThresholdAndTourCompletionIndependently() {
        var explorer = new Badge(new BadgeInput("EXP", "Explorer", "Three quests", BadgeRule.QUEST_COUNT, 3, true));
        var master = new Badge(new BadgeInput("MASTER", "Master", "Tour complete", BadgeRule.TOUR_COMPLETED, 1, true));
        assertThat(explorer.qualifies(2, true)).isFalse();
        assertThat(explorer.qualifies(3, false)).isTrue();
        assertThat(master.qualifies(20, false)).isFalse();
        assertThat(master.qualifies(1, true)).isTrue();
    }
}
