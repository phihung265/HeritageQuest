package vn.hq.tour;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TourTest {
    @Test void enforcesOrderAndPriorCompletions() {
        var a = new TourController.Quest("a","p1",1,50,true);
        var b = new TourController.Quest("b","p2",2,40,true);
        var items = List.of(a,b);
        assertEquals(422,assertThrows(Fault.class,() -> TourController.checkOrder(items,b,Set.of())).status);
        assertEquals(409,assertThrows(Fault.class,() -> TourController.checkOrder(items,a,Set.of("a"))).status);
        TourController.checkOrder(items,b,Set.of("a"));
    }
}
