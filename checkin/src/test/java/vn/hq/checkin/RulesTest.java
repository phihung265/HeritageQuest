package vn.hq.checkin;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    final Instant now=Instant.parse("2026-12-08T08:00:00Z");
    Visit visit(double latitude,double accuracy,int seconds) {
        return new Visit("t","q",latitude,105d,accuracy,now.plusSeconds(seconds));
    }
    Partners.Poi poi(String status) { return new Partners.Poi("p","POI",21,105,50,status); }
    void checkLocation(Visit v,String status) { Rules.verifyLocation(v,poi(status),now,50,120,15); }
    void quest(boolean participant,boolean active) {
        Rules.verifyQuest("u",visit(21,1,0),new Partners.Quest("t","q","u","p",participant,active,1,50));
    }
    void rejects(String code,Runnable call) { assertEquals(code,assertThrows(Fault.class,call::run).code); }
    @Test void membership() { rejects("NOT_PARTICIPANT",()->quest(false,true)); }
    @Test void task() { rejects("INVALID_QUEST",()->quest(true,false)); }
    @Test void inactivePoi() { rejects("POI_INACTIVE",()->checkLocation(visit(21,1,0),"INACTIVE")); }
    @Test void outside() { rejects("GEOFENCE_OUT_OF_RANGE",()->checkLocation(visit(22,1,0),"ACTIVE")); }
    @Test void accuracy() { rejects("GPS_INACCURATE",()->checkLocation(visit(21,51,0),"ACTIVE")); }
    @Test void timestamp() {
        rejects("INVALID_TIME",()->checkLocation(visit(21,1,-121),"ACTIVE"));
        rejects("INVALID_TIME",()->checkLocation(visit(21,1,16),"ACTIVE"));
    }
    @Test void completed() { rejects("QUEST_COMPLETED",()->Rules.requireIncomplete(true)); }
    @Test void inclusiveLimits() {
        quest(true,true);
        checkLocation(visit(21,50,-120),"ACTIVE");
        checkLocation(visit(21,50,15),"ACTIVE");
        Rules.requireIncomplete(false);
    }
}
