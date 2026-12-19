package com.heritagequest.tour.controller;
import com.heritagequest.tour.dto.Dtos.*;
import com.heritagequest.tour.service.TourService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class InternalTourControllerTest{
 @Test void verifyDelegates(){TourService s=mock(TourService.class);
  when(s.verify("tour-101","quest-201","usr-888")).thenReturn(new VerifyDto("tour-101","quest-201","poi-001","usr-888",true,1,true,50));
  var r=new InternalTourController(s).verify("tour-101","quest-201","usr-888");
  assertTrue(r.isSuccess());assertEquals(50,r.getData().expectedPoints());}
 @Test void questCountDelegates(){TourService s=mock(TourService.class);
  when(s.questCount("tour-101")).thenReturn(new QuestCountDto("tour-101",4));
  assertEquals(4,new InternalTourController(s).questCount("tour-101").getData().totalQuests());}
}
