package com.heritagequest.tour.repository;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TourRepository extends JpaRepository<Tour,String>{ List<Tour> findByStatusOrderByCreatedAtDesc(TourStatus s); }
