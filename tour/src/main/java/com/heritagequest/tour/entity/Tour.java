package com.heritagequest.tour.entity;
import jakarta.persistence.*;import java.time.Instant;
import com.heritagequest.tour.enums.*;

@Entity @Table(name="tours")
public class Tour{
 @Id @Column(length=64) private String id;
 @Column(nullable=false,length=200) private String name;
 @Column(length=2000) private String description;
 @Column(length=200) private String location;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private TourStatus status=TourStatus.DRAFT;
 @Column(name="cover_image_url",length=500) private String coverImageUrl;
 @Column(name="created_by",length=64) private String createdBy;
 @Column(name="created_at",nullable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 @Column(name="published_at") private Instant publishedAt;
 public Tour(){}
 public String getId(){return id;} public void setId(String v){id=v;}
 public String getName(){return name;} public void setName(String v){name=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;}
 public String getLocation(){return location;} public void setLocation(String v){location=v;}
 public TourStatus getStatus(){return status;} public void setStatus(TourStatus v){status=v;}
 public String getCoverImageUrl(){return coverImageUrl;} public void setCoverImageUrl(String v){coverImageUrl=v;}
 public String getCreatedBy(){return createdBy;} public void setCreatedBy(String v){createdBy=v;}
 public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
 public Instant getUpdatedAt(){return updatedAt;} public void setUpdatedAt(Instant v){updatedAt=v;}
 public Instant getPublishedAt(){return publishedAt;} public void setPublishedAt(Instant v){publishedAt=v;}
}
