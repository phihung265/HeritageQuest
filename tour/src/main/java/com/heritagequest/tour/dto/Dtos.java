package com.heritagequest.tour.dto;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
public final class Dtos{
 private Dtos(){}
 public record TourRequest(String id,@NotBlank(message="name không được trống") String name,String description,String location,String coverImageUrl){}
 public record QuestRequest(String id,String poiId,@NotBlank(message="title không được trống") String title,String description,
   @Min(value=1,message="questOrder phải >=1") int questOrder,@Min(value=0,message="points không âm") int points,QuestStatus status){}
 public record PoiLinkRequest(@NotBlank String poiId,Integer displayOrder){}
 public record ReorderRequest(@NotEmpty List<String> questIds){}
 public record TourDto(String id,String name,String description,String location,String status,String coverImageUrl,long questCount,long participantCount,List<String> poiIds,Instant publishedAt,Instant createdAt,Instant updatedAt){
  public static TourDto of(Tour t,long qc,long pc,List<String> pois){return new TourDto(t.getId(),t.getName(),t.getDescription(),t.getLocation(),t.getStatus().name(),t.getCoverImageUrl(),qc,pc,pois,t.getPublishedAt(),t.getCreatedAt(),t.getUpdatedAt());}}
 public record QuestDto(String id,String tourId,String poiId,String title,String description,int questOrder,int points,String status){
  public static QuestDto of(Quest q){return new QuestDto(q.getId(),q.getTourId(),q.getPoiId(),q.getTitle(),q.getDescription(),q.getQuestOrder(),q.getPoints(),q.getStatus().name());}}
 public record ParticipantDto(String tourId,String userId,boolean isParticipant,Instant joinedAt){}
 public record VerifyDto(String tourId,String questId,String poiId,String userId,boolean isParticipant,int questOrder,boolean isActive,int expectedPoints){}
 public record QuestCountDto(String tourId,long totalQuests){}
}
