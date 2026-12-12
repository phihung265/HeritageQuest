package com.heritagequest.progress.controller;

import com.heritagequest.progress.config.SecurityConfig;
import com.heritagequest.progress.dto.TourProgressDto;
import com.heritagequest.progress.service.ProgressService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test API public cho Tourist: user đọc từ header X-User-Id do Gateway inject.
 * Thiếu header → 401; có header → 200 với envelope chuẩn.
 */
@WebMvcTest(PublicProgressController.class)
@Import(SecurityConfig.class)
class PublicProgressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProgressService progressService;

    @Test
    void getMyTours_withoutUserHeader_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/progress/tours"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void getMyTours_withUserHeader_returns200() throws Exception {
        when(progressService.getUserTours("usr-888")).thenReturn(List.of(
                new TourProgressDto("tour-101", 4, 1, BigDecimal.valueOf(25.0),
                        "IN_PROGRESS", null, null)));

        mockMvc.perform(get("/api/v1/progress/tours").header("X-User-Id", "usr-888"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].tourId").value("tour-101"))
                .andExpect(jsonPath("$.data[0].progressPercent").value(25.0))
                .andExpect(jsonPath("$.data[0].status").value("IN_PROGRESS"));
    }

    @Test
    void getHistory_invalidSize_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/progress/history")
                        .header("X-User-Id", "usr-888")
                        .param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("BAD_REQUEST"));
    }
}
