package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.TourQuestCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TourQuestCountRepository extends JpaRepository<TourQuestCount, String> {
}
