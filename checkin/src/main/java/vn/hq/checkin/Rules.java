package vn.hq.checkin;

import java.time.Instant;
import java.util.*;

final class Rules {
    static void verifyQuest(String user, Visit v, Partners.Quest q) {
        if (!v.tourId().equals(q.tourId()) || !v.questId().equals(q.questId()) || !user.equals(q.userId()))
            throw new Fault(502,"INVALID_UPSTREAM","Tour trả dữ liệu sai định danh.");
        if (!q.isParticipant()) throw new Fault(403,"NOT_PARTICIPANT","Bạn chưa tham gia tour.");
        // TODO(contract) Tour owns sequence validation and rejects out-of-order quests.
        if (!q.isActive() || q.questOrder()<1) throw new Fault(422,"INVALID_QUEST","Nhiệm vụ không hợp lệ.");
    }

    static double verifyLocation(Visit v, Partners.Poi poi, Instant now, double maxAccuracy, long age, long future) {
        if (!"ACTIVE".equals(poi.status())) throw new Fault(422,"POI_INACTIVE","POI đang ngừng hoạt động.");
        if (v.accuracy() > maxAccuracy) throw new Fault(422,"GPS_INACCURATE","Sai số GPS quá lớn.");
        if (v.capturedAt().isBefore(now.minusSeconds(age)) || v.capturedAt().isAfter(now.plusSeconds(future)))
            throw new Fault(422,"INVALID_TIME","Thời gian lấy tọa độ không hợp lệ.");
        double distance = Geofence.meters(v.latitude(),v.longitude(),poi.latitude(),poi.longitude());
        if (distance > poi.geofenceRadius())
            throw new Fault(422,"GEOFENCE_OUT_OF_RANGE","Bạn đang ngoài vùng check-in.",
                    List.of(Map.of("field","distance","issue","Khoảng cách %.1f m, bán kính %.1f m.".formatted(distance,poi.geofenceRadius()))));
        return distance;
    }

    static void requireIncomplete(boolean completed) {
        // TODO(contract) Local uniqueness covers quests accepted by this Check-in service.
        if (completed) throw new Fault(409,"QUEST_COMPLETED","Nhiệm vụ đã được hoàn thành.");
    }
}
