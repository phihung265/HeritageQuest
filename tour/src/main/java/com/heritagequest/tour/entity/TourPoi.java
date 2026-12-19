package com.heritagequest.tour.entity;
import jakarta.persistence.*;import java.time.Instant;
import com.heritagequest.tour.enums.*;

@Entity @Table(name="tour_pois",uniqueConstraints=@UniqueConstraint(name="UQ_tour_poi",columnNames={"tour_id","poi_id"}))
public class TourPoi{
 @Id @Column(length=36) private String id;
 @Column(name="tour_id",nullable=false,length=64) private String tourId;
 @Column(name="poi_id",nullable=false,length=64) private String poiId; // chỉ lưu ID, không JOIN/FK chéo DB
 @Column(name="display_order",nullable=false) private int displayOrder;
 public TourPoi(){}
 public String getId(){return id;} public void setId(String v){id=v;}
 public String getTourId(){return tourId;} public void setTourId(String v){tourId=v;}
 public String getPoiId(){return poiId;} public void setPoiId(String v){poiId=v;}
 public int getDisplayOrder(){return displayOrder;} public void setDisplayOrder(int v){displayOrder=v;}
}
