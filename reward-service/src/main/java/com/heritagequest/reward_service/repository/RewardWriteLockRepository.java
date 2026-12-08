package com.heritagequest.reward_service.repository;

import com.heritagequest.reward_service.domain.RewardWriteLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RewardWriteLockRepository extends JpaRepository<RewardWriteLock, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from RewardWriteLock l where l.id = :id")
    RewardWriteLock lockForWrite(int id);
}
