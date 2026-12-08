package com.heritagequest.reward_service.repository;

import com.heritagequest.reward_service.domain.Badge;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BadgeRepository extends JpaRepository<Badge, String> {
    List<Badge> findAllByOrderByCodeAsc();
    List<Badge> findByActiveTrueOrderByCodeAsc();
}
