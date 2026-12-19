package vn.hq.catalog.tour;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import vn.hq.catalog.Fault;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TourEditorTest {
    private final JdbcTemplate db=mock(JdbcTemplate.class);
    private final TourEditor service=new TourEditor(db,new PublicationClient("http://poi","http://progress"));

    private MockHttpServletRequest as(String role) {
        var request=new MockHttpServletRequest();
        request.addHeader("X-User-Id","editor");
        request.addHeader("X-User-Role",role);
        return request;
    }

    @Test void noDraftAccessForTourists() {
        assertEquals(403,assertThrows(Fault.class,()->service.list(as("TOURIST"))).status);
        verifyNoInteractions(db);
    }

    @Test void repeatedPointIsRejectedEvenWithDifferentScores() {
        var stops=List.of(new TourEditor.Stop("a",20),new TourEditor.Stop("a",10));
        assertEquals("DUPLICATE_POI",assertThrows(Fault.class,()->TourEditor.validateStops(stops)).code);
        TourEditor.validateStops(List.of(new TourEditor.Stop("a",0),new TourEditor.Stop("b",10)));
    }

    @Test void cannotDeleteSomeoneElsesDraft() {
        when(db.queryForList(contains("UPDLOCK"),eq("a")))
            .thenReturn(List.of(Map.of("ownerId","other","revision",1,"state","DRAFT")));
        assertEquals(403,assertThrows(Fault.class,()->service.remove(as("ORGANIZER"),"a",1)).status);
    }

    @Test void publicationIsImmutableEvenForAdmin() {
        when(db.queryForList(contains("UPDLOCK"),eq("a")))
            .thenReturn(List.of(Map.of("ownerId","other","revision",2,"state","PUBLISHED")));
        assertEquals("STALE_REVISION",assertThrows(Fault.class,()->service.remove(as("ADMIN"),"a",1)).code);
        assertEquals("TOUR_LOCKED",assertThrows(Fault.class,()->service.remove(as("ADMIN"),"a",2)).code);
    }
}
