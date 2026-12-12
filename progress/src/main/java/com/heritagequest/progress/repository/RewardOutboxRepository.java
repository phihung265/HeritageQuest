package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.RewardOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface RewardOutboxRepository extends JpaRepository<RewardOutbox, String> {

    /**
     * Các bản ghi tới lượt retry: trạng thái PENDING/FAILED và
     * (chưa hẹn giờ retry — tức vừa tạo xong — hoặc đã tới giờ hẹn).
     */
    @Query("SELECT o FROM RewardOutbox o WHERE o.status IN ('PENDING', 'FAILED') "
            + "AND (o.nextRetryAt IS NULL OR o.nextRetryAt <= :now) ORDER BY o.createdAt ASC")
    List<RewardOutbox> findDueForRetry(@Param("now") Instant now);

    List<RewardOutbox> findByUserIdAndTourId(String userId, String tourId);
}
