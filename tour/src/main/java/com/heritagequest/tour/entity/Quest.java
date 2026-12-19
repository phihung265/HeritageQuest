package com.heritagequest.tour.entity;
import jakarta.persistence.*;import java.time.Instant;
import com.heritagequest.tour.enums.*;

@Entity @Table(name="quests",uniqueConstraints=@UniqueConstraint(name="UQ_quest_tour_order",columnNames={"tour_id","quest_order"}))
public class Quest{
 @Id @Column(length=64) private String id;
 @Column(name="tour_id",nullable=false,length=64) private String tourId;
 @Column(name="poi_id",length=64) private String poiId; // ID của POI Service, không FK chéo DB
 @Column(nullable=false,length=200) private String title;
 @Column(length=2000) private String description;
 @Column(name="quest_order",nullable=false) private int questOrder;
 @Column(nullable=false) private int points;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private QuestStatus status=QuestStatus.ACTIVE;
 @Column(name="created_at",nullable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 public Quest(){}
 public String getId(){return id;} public void setId(String v){id=v;}
 public String getTourId(){return tourId;} public void setTourId(String v){tourId=v;}
 public String getPoiId(){return poiId;} public void setPoiId(String v){poiId=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;}
 public int getQuestOrder(){return questOrder;} public void setQuestOrder(int v){questOrder=v;}
 public int getPoints(){return points;} public void setPoints(int v){points=v;}
 public QuestStatus getStatus(){return status;} public void setStatus(QuestStatus v){status=v;}
 public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
 public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
}
