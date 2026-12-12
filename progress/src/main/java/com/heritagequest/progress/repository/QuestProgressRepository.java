package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.QuestProgress;
import com.heritagequest.progress.enums.QuestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuestProgressRepository extends JpaRepository<QuestProgress, String> {

    Optional<QuestProgress> findByUserIdAndTourIdAndQuestId(String userId, String tourId, String questId);

    List<QuestProgress> findByUserIdAndTourId(String userId, String tourId);

    long countByUserIdAndTourIdAndStatus(String userId, String tourId, QuestStatus status);
}
