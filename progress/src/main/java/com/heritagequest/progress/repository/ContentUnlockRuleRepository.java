package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.ContentUnlockRule;
import com.heritagequest.progress.enums.TriggerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContentUnlockRuleRepository extends JpaRepository<ContentUnlockRule, String> {

    void deleteByTourId(String tourId);

    /** Quy tắc mở khóa khi hoàn thành một quest cụ thể. */
    List<ContentUnlockRule> findByTourIdAndQuestIdAndTriggerType(String tourId, String questId,
                                                                 TriggerType triggerType);

    /** Quy tắc mở khóa khi hoàn thành toàn bộ tour (questId = null). */
    List<ContentUnlockRule> findByTourIdAndTriggerType(String tourId, TriggerType triggerType);
}
