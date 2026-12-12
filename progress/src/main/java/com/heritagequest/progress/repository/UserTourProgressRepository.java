package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.UserTourProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserTourProgressRepository extends JpaRepository<UserTourProgress, String> {

    Optional<UserTourProgress> findByUserIdAndTourId(String userId, String tourId);

    List<UserTourProgress> findByUserId(String userId);

    List<UserTourProgress> findByTourId(String tourId);
}
