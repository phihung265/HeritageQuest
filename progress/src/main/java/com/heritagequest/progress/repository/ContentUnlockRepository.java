package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.ContentUnlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContentUnlockRepository extends JpaRepository<ContentUnlock, String> {

    boolean existsByUserIdAndContentId(String userId, String contentId);

    List<ContentUnlock> findByUserIdAndTourIdOrderByUnlockedAtAsc(String userId, String tourId);

    List<ContentUnlock> findByUserIdOrderByUnlockedAtDesc(String userId);
}
