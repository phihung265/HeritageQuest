package com.heritagequest.progress.repository;

import com.heritagequest.progress.entity.TourQuestCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface TourQuestCountRepository extends JpaRepository<TourQuestCount, String> {
    // Serialize a timed-out PUT and its retry, even before the first insert.
    @Query(value = """
            SELECT * FROM dbo.tour_quest_count WITH (UPDLOCK, HOLDLOCK)
            WHERE tour_id = CAST(?1 AS varchar(64))
            """, nativeQuery = true)
    Optional<TourQuestCount> lockDefinition(String tourId);
}
