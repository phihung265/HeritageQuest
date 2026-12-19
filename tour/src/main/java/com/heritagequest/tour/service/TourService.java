package com.heritagequest.tour.service;
import com.heritagequest.tour.client.ProgressClient;
import com.heritagequest.tour.common.BusinessException;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import com.heritagequest.tour.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
@Service
public class TourService{
 private final TourRepository tours; private final QuestRepository quests;
 private final TourParticipantRepository participants; private final TourPoiRepository tourPois;
 private final ProgressClient progress;
 public TourService(TourRepository t,QuestRepository q,TourParticipantRepository p,TourPoiRepository tp,ProgressClient pc){
  tours=t;quests=q;participants=p;tourPois=tp;progress=pc;}
 // ---- query ----
 public List<TourDto> listPublished(){return tours.findByStatusOrderByCreatedAtDesc(TourStatus.PUBLISHED).stream().map(this::dto).toList();}
 public List<TourDto> listAll(){return tours.findAll().stream().map(this::dto).toList();}
 public TourDto getTour(String id,boolean publishedOnly){Tour t=mustTour(id);
  if(publishedOnly&&t.getStatus()!=TourStatus.PUBLISHED) throw BusinessException.notFound("Tour không tồn tại hoặc chưa xuất bản: "+id);
  return dto(t);}
 public List<QuestDto> listQuests(String tourId,boolean activeOnly){mustTour(tourId);
  List<Quest> qs=activeOnly?quests.findByTourIdAndStatusOrderByQuestOrderAsc(tourId,QuestStatus.ACTIVE)
                           :quests.findByTourIdOrderByQuestOrderAsc(tourId);
  return qs.stream().map(QuestDto::of).toList();}
 public TourDto dto(Tour t){return TourDto.of(t,quests.countByTourIdAndStatus(t.getId(),QuestStatus.ACTIVE),
   participants.countByTourId(t.getId()),tourPois.findByTourIdOrderByDisplayOrderAsc(t.getId()).stream().map(TourPoi::getPoiId).toList());}
 public Tour mustTour(String id){return tours.findById(id).orElseThrow(()->BusinessException.notFound("Tour không tồn tại: "+id));}
 // ---- admin tour ----
 @Transactional public TourDto createTour(TourRequest r,String userId){
  Tour t=new Tour(); t.setId(blank(r.id())?"tour-"+UUID.randomUUID().toString().substring(0,8):r.id().trim());
  if(tours.existsById(t.getId())) throw BusinessException.conflict("Tour đã tồn tại: "+t.getId());
  apply(t,r); t.setStatus(TourStatus.DRAFT); t.setCreatedBy(userId);
  t.setCreatedAt(Instant.now()); t.setUpdatedAt(Instant.now());
  return dto(tours.save(t));}
 @Transactional public TourDto updateTour(String id,TourRequest r){Tour t=mustTour(id);apply(t,r);t.setUpdatedAt(Instant.now());return dto(tours.save(t));}
 private void apply(Tour t,TourRequest r){t.setName(r.name().trim());t.setDescription(r.description());t.setLocation(r.location());t.setCoverImageUrl(r.coverImageUrl());}
 @Transactional public TourDto publish(String id){Tour t=mustTour(id);
  if(quests.countByTourIdAndStatus(id,QuestStatus.ACTIVE)==0) throw BusinessException.unprocessable("Tour chưa có nhiệm vụ ACTIVE nào, không xuất bản được.");
  t.setStatus(TourStatus.PUBLISHED); t.setPublishedAt(Instant.now()); t.setUpdatedAt(Instant.now());
  TourDto d=dto(tours.save(t)); notifyCount(id); return d;}
 @Transactional public TourDto unpublish(String id){Tour t=mustTour(id);t.setStatus(TourStatus.DRAFT);t.setUpdatedAt(Instant.now());return dto(tours.save(t));}
 @Transactional public TourDto archive(String id){Tour t=mustTour(id);t.setStatus(TourStatus.ARCHIVED);t.setUpdatedAt(Instant.now());return dto(tours.save(t));}
 @Transactional public void deleteTour(String id){mustTour(id);
  if(participants.countByTourId(id)>0) throw BusinessException.conflict("Tour đã có người tham gia, hãy archive thay vì xóa.");
  quests.findByTourIdOrderByQuestOrderAsc(id).forEach(quests::delete);
  tourPois.findByTourIdOrderByDisplayOrderAsc(id).forEach(tourPois::delete);
  tours.deleteById(id);}
 // ---- admin quest ----
 @Transactional public QuestDto createQuest(String tourId,QuestRequest r){mustTour(tourId);
  Quest q=new Quest(); q.setId(blank(r.id())?"quest-"+UUID.randomUUID().toString().substring(0,8):r.id().trim());
  if(quests.existsById(q.getId())) throw BusinessException.conflict("Quest đã tồn tại: "+q.getId());
  q.setTourId(tourId); apply(q,r); q.setCreatedAt(Instant.now()); q.setUpdatedAt(Instant.now());
  QuestDto d=QuestDto.of(quests.save(q)); linkPoiInternal(tourId,r.poiId()); notifyCount(tourId); return d;}
 @Transactional public QuestDto updateQuest(String tourId,String questId,QuestRequest r){
  Quest q=quests.findByIdAndTourId(questId,tourId).orElseThrow(()->BusinessException.notFound("Quest không thuộc tour: "+questId));
  apply(q,r); q.setUpdatedAt(Instant.now()); QuestDto d=QuestDto.of(quests.save(q));
  linkPoiInternal(tourId,r.poiId()); notifyCount(tourId); return d;}
 private void apply(Quest q,QuestRequest r){q.setPoiId(blank(r.poiId())?null:r.poiId().trim());q.setTitle(r.title().trim());
  q.setDescription(r.description());q.setQuestOrder(r.questOrder());q.setPoints(r.points());
  q.setStatus(r.status()==null?QuestStatus.ACTIVE:r.status());}
 @Transactional public void deleteQuest(String tourId,String questId){
  Quest q=quests.findByIdAndTourId(questId,tourId).orElseThrow(()->BusinessException.notFound("Quest không thuộc tour: "+questId));
  quests.delete(q); notifyCount(tourId);}
 /** Sắp xếp lại thứ tự: questIds theo đúng thứ tự mong muốn (1..n). Dùng order tạm âm để tránh trùng unique. */
 @Transactional public List<QuestDto> reorder(String tourId,List<String> questIds){mustTour(tourId);
  List<Quest> all=quests.findByTourIdOrderByQuestOrderAsc(tourId);
  if(questIds.size()!=all.size()||!new HashSet<>(questIds).equals(new HashSet<>(all.stream().map(Quest::getId).toList())))
   throw BusinessException.badRequest("questIds phải chứa đúng toàn bộ quest của tour, không thừa/thiếu/trùng.");
  Map<String,Quest> byId=new HashMap<>(); all.forEach(q->byId.put(q.getId(),q));
  for(int i=0;i<questIds.size();i++){Quest q=byId.get(questIds.get(i));q.setQuestOrder(-(i+1));quests.save(q);}
  quests.flush();
  for(int i=0;i<questIds.size();i++){Quest q=byId.get(questIds.get(i));q.setQuestOrder(i+1);q.setUpdatedAt(Instant.now());quests.save(q);}
  return listQuests(tourId,false);}
 // ---- POI link (chỉ lưu poiId) ----
 @Transactional public TourDto linkPoi(String tourId,PoiLinkRequest r){mustTour(tourId);
  if(!tourPois.existsByTourIdAndPoiId(tourId,r.poiId().trim())){
   TourPoi tp=new TourPoi();tp.setId(UUID.randomUUID().toString());tp.setTourId(tourId);tp.setPoiId(r.poiId().trim());
   tp.setDisplayOrder(r.displayOrder()==null?tourPois.findByTourIdOrderByDisplayOrderAsc(tourId).size()+1:r.displayOrder());
   tourPois.save(tp);}
  return dto(mustTour(tourId));}
 private void linkPoiInternal(String tourId,String poiId){if(!blank(poiId)) linkPoi(tourId,new PoiLinkRequest(poiId,null));}
 @Transactional public TourDto unlinkPoi(String tourId,String poiId){mustTour(tourId);tourPois.deleteByTourIdAndPoiId(tourId,poiId);return dto(mustTour(tourId));}
 // ---- participant ----
 @Transactional public ParticipantDto join(String tourId,String userId){
  if(blank(userId)) throw BusinessException.unauthorized("Thiếu X-User-Id (Gateway chưa inject).");
  Tour t=mustTour(tourId);
  if(t.getStatus()!=TourStatus.PUBLISHED) throw BusinessException.unprocessable("Tour chưa xuất bản, chưa tham gia được.");
  return participants.findByTourIdAndUserId(tourId,userId)
   .map(p->new ParticipantDto(tourId,userId,true,p.getJoinedAt()))
   .orElseGet(()->{TourParticipant p=new TourParticipant();p.setId(UUID.randomUUID().toString());
     p.setTourId(tourId);p.setUserId(userId);p.setJoinedAt(Instant.now());participants.save(p);
     return new ParticipantDto(tourId,userId,true,p.getJoinedAt());});}
 public ParticipantDto checkParticipant(String tourId,String userId){mustTour(tourId);
  return participants.findByTourIdAndUserId(tourId,userId)
   .map(p->new ParticipantDto(tourId,userId,true,p.getJoinedAt()))
   .orElseGet(()->new ParticipantDto(tourId,userId,false,null));}
 public List<TourDto> myTours(String userId){
  if(blank(userId)) throw BusinessException.unauthorized("Thiếu X-User-Id (Gateway chưa inject).");
  return participants.findByUserIdOrderByJoinedAtDesc(userId).stream()
   .map(p->tours.findById(p.getTourId())).flatMap(Optional::stream)
   .filter(t->t.getStatus()==TourStatus.PUBLISHED).map(this::dto).toList();}
 // ---- internal ----
 /** Contract v1.0 mục 4 API 2: xác minh quest thuộc tour hợp lệ + user đã tham gia. */
 public VerifyDto verify(String tourId,String questId,String userId){
  Tour t=mustTour(tourId);
  Quest q=quests.findByIdAndTourId(questId,tourId)
   .orElseThrow(()->BusinessException.notFound("Quest không thuộc tour này: "+questId));
  if(blank(userId)) throw BusinessException.badRequest("Thiếu userId.");
  boolean participant=participants.existsByTourIdAndUserId(tourId,userId);
  if(!participant) throw BusinessException.forbidden("User chưa tham gia tour này: "+userId);
  boolean active=t.getStatus()==TourStatus.PUBLISHED&&q.getStatus()==QuestStatus.ACTIVE;
  return new VerifyDto(tourId,questId,q.getPoiId(),userId,participant,q.getQuestOrder(),active,q.getPoints());}
 public QuestCountDto questCount(String tourId){mustTour(tourId);
  return new QuestCountDto(tourId,quests.countByTourIdAndStatus(tourId,QuestStatus.ACTIVE));}
 public void notifyCount(String tourId){progress.notifyQuestCount(tourId,quests.countByTourIdAndStatus(tourId,QuestStatus.ACTIVE));}
 private boolean blank(String s){return s==null||s.isBlank();}
}
