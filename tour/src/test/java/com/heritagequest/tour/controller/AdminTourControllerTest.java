package com.heritagequest.tour.controller;

import com.heritagequest.tour.common.BusinessException;
import com.heritagequest.tour.config.UserContext;
import com.heritagequest.tour.service.IdempotencyService;
import com.heritagequest.tour.service.TourService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminTourControllerTest {
    private final TourService tours = mock(TourService.class);
    private final AdminTourController admin = new AdminTourController(tours, mock(IdempotencyService.class));

    @AfterEach void clear() { UserContext.clear(); }

    @Test void rejectsMissingIdentityOrRole() {
        assertEquals(401, assertThrows(BusinessException.class, admin::list).getHttpStatus().value());
        UserContext.set("guest", null);
        assertEquals(403, assertThrows(BusinessException.class, admin::list).getHttpStatus().value());
        UserContext.set("guest", "TOURIST");
        assertEquals(403, assertThrows(BusinessException.class, admin::list).getHttpStatus().value());
        verifyNoInteractions(tours);
    }

    @Test void permitsEditor() {
        UserContext.set("editor", "ORGANIZER");
        admin.list();
        verify(tours).listAll();
    }
}
