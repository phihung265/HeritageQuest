package com.heritagequest.tour.entity;
import jakarta.persistence.*;import java.time.Instant;
import com.heritagequest.tour.enums.*;

@Entity @Table(name="tour_participants",uniqueConstraints=@UniqueConstraint(name="UQ_participant",columnNames={"tour_id","user_id"}))
public class TourParticipant{
 @Id @Column(length=36) private String id;
 @Column(name="tour_id",nullable=false,length=64) private String tourId;
 @Column(name="user_id",nullable=false,length=64) private String userId; // ID từ Gateway/JWT
 @Column(name="joined_at",nullable=false) private Instant joinedAt;
 public TourParticipant(){}
 public String getId(){return id;} public void setId(String v){id=v;}
 public String getTourId(){return tourId;} public void setTourId(String v){tourId=v;}
 public String getUserId(){return userId;} public void setUserId(String v){userId=v;}
 public Instant getJoinedAt(){return joinedAt;} public void setJoinedAt(Instant v){joinedAt=v;}
}
