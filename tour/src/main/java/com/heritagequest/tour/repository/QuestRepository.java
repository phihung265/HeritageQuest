package com.heritagequest.tour.repository;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface QuestRepository extends JpaRepository<Quest,String>{ List<Quest> findByTourIdOrderByQuestOrderAsc(String tourId); List<Quest> findByTourIdAndStatusOrderByQuestOrderAsc(String tourId,QuestStatus s); long countByTourIdAndStatus(String tourId,QuestStatus s); Optional<Quest> findByIdAndTourId(String id,String tourId); }
