package com.heritagequest.reward_service.repository;

import com.heritagequest.reward_service.domain.RewardTransaction;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RewardTransactionRepository extends JpaRepository<RewardTransaction, UUID> {
    Optional<RewardTransaction> findByIdempotencyKey(UUID key);

    boolean existsByCheckInId(String checkInId);

    boolean existsByUserIdAndTourIdAndQuestId(String userId, String tourId, String questId);

    long countByUserId(String userId);

    @Query("select coalesce(sum(t.points), 0) from RewardTransaction t where t.userId = :userId")
    long totalPoints(String userId);

    @Query("""
            select t.userId as userId, sum(t.points) as points
            from RewardTransaction t
            where t.tourId = :tourId
            group by t.userId
            order by sum(t.points) desc, t.userId asc
            """)
    List<TourScore> tourScores(String tourId, Pageable pageable);

    interface TourScore {
        String getUserId();
        long getPoints();
    }
}
