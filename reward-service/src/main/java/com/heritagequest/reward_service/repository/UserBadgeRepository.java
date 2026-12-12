package com.heritagequest.reward_service.repository;

import com.heritagequest.reward_service.domain.UserBadge;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserBadgeRepository extends JpaRepository<UserBadge, UUID> {
    @EntityGraph(attributePaths = "badge")
    List<UserBadge> findByUserIdOrderByAwardedAtDescBadgeCodeAsc(String userId);

    @EntityGraph(attributePaths = "badge")
    List<UserBadge> findByTransactionIdOrderByBadgeCodeAsc(UUID transactionId);
}
