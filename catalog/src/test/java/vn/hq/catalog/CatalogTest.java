package vn.hq.catalog;

import vn.hq.catalog.poi.PoiController;
import vn.hq.catalog.tour.TourController;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CatalogTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final ProgressClient progress = mock(ProgressClient.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PoiController(db,progress)).setControllerAdvice(new Api()).build();

    @Test void enforcesOrderAndPriorCompletions() {
        var a = new TourController.Quest("a","p1",1,50,true);
        var b = new TourController.Quest("b","p2",2,40,true);
        var items = List.of(a,b);
        assertEquals(422,assertThrows(Fault.class,() -> TourController.checkOrder(items,b,Set.of())).status);
        assertEquals(409,assertThrows(Fault.class,() -> TourController.checkOrder(items,a,Set.of("a"))).status);
        TourController.checkOrder(items,b,Set.of("a"));
    }

    @Test void geofenceRejectsInactiveAndMissing() throws Exception {
        when(db.queryForList(anyString(),eq("closed"))).thenReturn(List.of(Map.of("status","INACTIVE")));
        mvc.perform(get("/internal/v1/pois/closed/geofence")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("POI_INACTIVE"));
        mvc.perform(get("/internal/v1/pois/missing/geofence")).andExpect(status().isNotFound());
    }

    @Test void invalidJsonAndRevisionAreClientErrorsWithoutWrites() throws Exception {
        mvc.perform(post("/api/v1/pois").header("X-User-Id","a").header("X-User-Role","ADMIN")
                        .contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
        mvc.perform(delete("/api/v1/pois/p").param("revision","abc")
                        .header("X-User-Id","a").header("X-User-Role","ADMIN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
        verifyNoInteractions(db,progress);
    }

    @Test void checksUnlockForRequestingUser() throws Exception {
        when(db.queryForList(anyString(),eq("p"))).thenReturn(List.of(Map.of("contentId","c","story","secret")));
        when(progress.unlocked("alice","c")).thenReturn(true);
        mvc.perform(get("/api/v1/pois/p/content").header("X-User-Id","bob")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/pois/p/content").header("X-User-Id","alice"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.story").value("secret"));
    }

    @Test void emptySearchListsAllWithoutRevealingStory() throws Exception {
        Map<String,Object> row = new HashMap<>(Map.of("poiId","p","ownerId","other","story","secret"));
        when(db.queryForList(contains("ORDER BY p.poiId"))).thenReturn(List.of(row));
        mvc.perform(get("/api/v1/pois").header("X-User-Id","a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].poiId").value("p"))
                .andExpect(jsonPath("$.data[0].story").doesNotExist())
                .andExpect(jsonPath("$.data[0].ownerId").doesNotExist());
    }

    @Test void hiddenPointCannotBeReadOrUsedForCheckin() throws Exception {
        when(db.queryForList(anyString(),eq("h"))).thenReturn(List.of(
                Map.of("ownerId","owner","hidden",true,"status","ACTIVE","story","secret","contentId","c")));
        mvc.perform(get("/api/v1/pois/h").header("X-User-Id","visitor")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/pois/h/content").header("X-User-Id","visitor")).andExpect(status().isNotFound());
        mvc.perform(get("/internal/v1/pois/h/geofence")).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/v1/pois/h").header("X-User-Id","owner").header("X-User-Role","ORGANIZER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.story").value("secret"));
        verifyNoInteractions(progress);
    }

    @Test void rejectsInvalidLocationBeforeWriting() throws Exception {
        mvc.perform(post("/api/v1/pois").header("X-User-Id","a").header("X-User-Role","ADMIN")
                .contentType("application/json").content("""
                    {"poiId":"p","name":"A","description":"B","latitude":91,"longitude":0,
                     "geofenceRadius":50,"status":"ACTIVE"}
                    """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(db);
    }
}
