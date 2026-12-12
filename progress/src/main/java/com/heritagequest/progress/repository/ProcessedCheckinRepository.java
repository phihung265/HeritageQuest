package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.ProcessedCheckin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProcessedCheckinRepository extends JpaRepository<ProcessedCheckin, String> {

    Optional<ProcessedCheckin> findByIdempotencyKey(String idempotencyKey);
}
