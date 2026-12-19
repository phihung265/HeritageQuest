package com.heritagequest.tour.service;
import com.heritagequest.tour.client.ProgressClient;
import com.heritagequest.tour.common.BusinessException;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.entity.*;
import com.heritagequest.tour.enums.*;
import com.heritagequest.tour.repository.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class TourServiceTest{
 TourRepository tours=mock(TourRepository.class); QuestRepository quests=mock(QuestRepository.class);
 TourParticipantRepository parts=mock(TourParticipantRepository.class); TourPoiRepository pois=mock(TourPoiRepository.class);
 ProgressClient progress=mock(ProgressClient.class);
 TourService svc=new TourService(tours,quests,parts,pois,progress);
 Tour tour(String id,TourStatus st){Tour t=new Tour();t.setId(id);t.setName("Văn Miếu");t.setStatus(st);
  t.setCreatedAt(Instant.now());t.setUpdatedAt(Instant.now());return t;}
 Quest quest(String id,int order){Quest q=new Quest();q.setId(id);q.setTourId("tour-101");q.setPoiId("poi-001");
  q.setTitle("Khuê Văn Các");q.setQuestOrder(order);q.setPoints(50);q.setStatus(QuestStatus.ACTIVE);
  q.setCreatedAt(Instant.now());q.setUpdatedAt(Instant.now());return q;}
 @BeforeEach void stub(){when(pois.findByTourIdOrderByDisplayOrderAsc(anyString())).thenReturn(List.of());
  when(quests.countByTourIdAndStatus(anyString(),any())).thenReturn(4L);
  when(parts.countByTourId(anyString())).thenReturn(1L);}
 @Test void publishWithoutQuestRejected(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.DRAFT)));
  when(quests.countByTourIdAndStatus("tour-101",QuestStatus.ACTIVE)).thenReturn(0L);
  assertThrows(BusinessException.class,()->svc.publish("tour-101"));}
 @Test void publishOkNotifiesProgress(){Tour t=tour("tour-101",TourStatus.DRAFT);
  when(tours.findById("tour-101")).thenReturn(Optional.of(t));when(tours.save(any())).thenAnswer(i->i.getArgument(0));
  assertEquals("PUBLISHED",svc.publish("tour-101").status());verify(progress).notifyQuestCount("tour-101",4L);}
 @Test void joinPublishedOk(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(parts.findByTourIdAndUserId("tour-101","usr-1")).thenReturn(Optional.empty());
  assertTrue(svc.join("tour-101","usr-1").isParticipant());}
 @Test void joinDraftRejected(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.DRAFT)));
  assertThrows(BusinessException.class,()->svc.join("tour-101","usr-1"));}
 @Test void joinIdempotent(){TourParticipant p=new TourParticipant();p.setJoinedAt(Instant.now());
  when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(parts.findByTourIdAndUserId("tour-101","usr-888")).thenReturn(Optional.of(p));
  assertTrue(svc.join("tour-101","usr-888").isParticipant());verify(parts,never()).save(any());}
 @Test void verifyContractShape(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(quests.findByIdAndTourId("quest-201","tour-101")).thenReturn(Optional.of(quest("quest-201",1)));
  when(parts.existsByTourIdAndUserId("tour-101","usr-888")).thenReturn(true);
  VerifyDto v=svc.verify("tour-101","quest-201","usr-888");
  assertEquals("poi-001",v.poiId());assertEquals(1,v.questOrder());assertEquals(50,v.expectedPoints());assertTrue(v.isActive());}
 @Test void verifyNonParticipantForbidden(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(quests.findByIdAndTourId("quest-201","tour-101")).thenReturn(Optional.of(quest("quest-201",1)));
  when(parts.existsByTourIdAndUserId("tour-101","usr-x")).thenReturn(false);
  BusinessException e=assertThrows(BusinessException.class,()->svc.verify("tour-101","quest-201","usr-x"));
  assertEquals(403,e.getHttpStatus().value());}
 @Test void verifyQuestNotInTour404(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(quests.findByIdAndTourId("quest-999","tour-101")).thenReturn(Optional.empty());
  assertEquals(404,assertThrows(BusinessException.class,()->svc.verify("tour-101","quest-999","usr-888")).getHttpStatus().value());}
 @Test void questCount(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  assertEquals(4L,svc.questCount("tour-101").totalQuests());}
 @Test void createQuestLinksPoiAndNotifies(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(quests.existsById("quest-205")).thenReturn(false);when(quests.save(any())).thenAnswer(i->i.getArgument(0));
  when(pois.existsByTourIdAndPoiId("tour-101","poi-005")).thenReturn(false);
  QuestDto d=svc.createQuest("tour-101",new QuestRequest("quest-205","poi-005","Cổng mới",null,5,30,null));
  assertEquals("poi-005",d.poiId());verify(pois).save(any());verify(progress).notifyQuestCount("tour-101",4L);}
 @Test void reorderRejectsIncompleteList(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(quests.findByTourIdOrderByQuestOrderAsc("tour-101")).thenReturn(List.of(quest("quest-201",1),quest("quest-202",2)));
  assertThrows(BusinessException.class,()->svc.reorder("tour-101",List.of("quest-201")));}
 @Test void checkParticipantFalse(){when(tours.findById("tour-101")).thenReturn(Optional.of(tour("tour-101",TourStatus.PUBLISHED)));
  when(parts.findByTourIdAndUserId("tour-101","usr-x")).thenReturn(Optional.empty());
  assertFalse(svc.checkParticipant("tour-101","usr-x").isParticipant());}
 @Test void mineDoesNotExposeWithdrawnTours(){
  var memberships = new ArrayList<TourParticipant>();
  for (TourStatus status : TourStatus.values()) {
   var member = new TourParticipant();
   member.setTourId(status.name());
   memberships.add(member);
   when(tours.findById(status.name())).thenReturn(Optional.of(tour(status.name(),status)));
  }
  when(parts.findByUserIdOrderByJoinedAtDesc("usr")).thenReturn(memberships);
  assertEquals(List.of("PUBLISHED"),svc.myTours("usr").stream().map(TourDto::status).toList());
 }
}
