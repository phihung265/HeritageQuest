package com.heritagequest.tour.repository;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TourPoiRepository extends JpaRepository<TourPoi,String>{ List<TourPoi> findByTourIdOrderByDisplayOrderAsc(String t); boolean existsByTourIdAndPoiId(String t,String p); void deleteByTourIdAndPoiId(String t,String p); }
