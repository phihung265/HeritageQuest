package com.heritagequest.tour.controller;

import com.heritagequest.tour.common.GlobalExceptionHandler;
import com.heritagequest.tour.dto.Dtos.QuestRequest;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class QuestValidationTest {
    @Test void questRequiresPoiThatFitsTheSchema() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (String poi : new String[]{null, " ", "p".repeat(65)}) {
                var errors = validator.validate(new QuestRequest(null, poi, "Stop", null, 1, 1, null));
                assertTrue(errors.stream().anyMatch(e -> e.getPropertyPath().toString().equals("poiId")));
            }
        }
    }

    @Test void duplicateOrderIsAConflictWithoutDatabaseDetails() {
        var error = new DataIntegrityViolationException("insert",
                new SQLException("UQ_quest_tour_order", "23000", 2627));
        var response = new GlobalExceptionHandler().handleConstraintConflict(error, new MockHttpServletRequest());
        assertEquals(409, response.getStatusCode().value());
        assertEquals("CONFLICT", response.getBody().getError().getCode());
        assertFalse(response.getBody().getError().getMessage().contains("UQ_quest_tour_order"));
    }
}
