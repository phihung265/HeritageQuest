package com.heritagequest.tour.repository;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TourParticipantRepository extends JpaRepository<TourParticipant,String>{ boolean existsByTourIdAndUserId(String t,String u); Optional<TourParticipant> findByTourIdAndUserId(String t,String u); List<TourParticipant> findByUserIdOrderByJoinedAtDesc(String u); long countByTourId(String t); }
