package vn.hq.checkin;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeofenceTest {
    @Test void measuredDistances() {
        assertEquals(0, Geofence.meters(21,105,21,105));
        assertEquals(111195, Geofence.meters(0,0,1,0), 1);
        assertEquals(222.39, Geofence.meters(0,179.999,0,-179.999), .02);
        assertEquals(Math.PI * 6371000, Geofence.meters(0,0,0,180), .01);
    }
}
