package vn.hq.checkin;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReplayTest {
    @Test void preservesStoredResultIncludingRejection() {
        for (int status:new int[]{201,422})
            assertEquals(new Verification.Reply(status,"saved"),Verification.replay("hash","hash",status,"saved"));
    }
    @Test void rejectsKeyReuseWithDifferentPayload() {
        assertEquals(409,assertThrows(Fault.class,()->Verification.replay("new","old",201,"saved")).status);
    }
}
