package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.ExperienceHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ExperienceHistoryRepository extends JpaRepository<ExperienceHistory, String> {

    Page<ExperienceHistory> findByUserIdAndTourIdOrderByCreatedAtDesc(String userId, String tourId,
                                                                      Pageable pageable);

    Page<ExperienceHistory> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);
}
