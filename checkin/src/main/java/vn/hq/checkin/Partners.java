package vn.hq.checkin;

interface Partners {
    record Quest(String tourId,String questId,String userId,String poiId,boolean isParticipant,
                 boolean isActive,int questOrder,int expectedPoints) {}
    record Poi(String poiId,String name,double latitude,double longitude,double geofenceRadius,String status) {}
    Quest quest(String user, Visit visit);
    Poi poi(String poiId);
}
