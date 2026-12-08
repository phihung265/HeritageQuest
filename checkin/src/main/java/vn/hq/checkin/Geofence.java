package vn.hq.checkin;

final class Geofence {
    private static double halfSineSquared(double degrees) {
        return Math.pow(Math.sin(Math.toRadians(degrees) / 2), 2);
    }

    static double meters(double lat, double lon, double targetLat, double targetLon) {
        double a = halfSineSquared(targetLat - lat) + Math.cos(Math.toRadians(lat))
                * Math.cos(Math.toRadians(targetLat)) * halfSineSquared(targetLon - lon);
        return 6371000 * 2 * Math.asin(Math.sqrt(Math.clamp(a, 0, 1)));
    }
}
