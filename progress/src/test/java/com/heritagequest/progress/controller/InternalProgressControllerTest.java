package com.heritagequest.progress.controller;

import com.heritagequest.progress.common.BusinessException;
import com.heritagequest.progress.config.SecurityConfig;
import com.heritagequest.progress.dto.CheckInResponseData;
import com.heritagequest.progress.service.ProgressService;
import com.heritagequest.progress.service.RewardOutboxService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test endpoint check-in của Huy (contract v1.0 mục 4.3):
 * envelope đúng chuẩn, 201 khi mới / 200 khi replay, 400 thiếu
 * Idempotency-Key hoặc sai body, 409 khi quest đã hoàn thành.
 */
@WebMvcTest(InternalProgressController.class)
@Import(SecurityConfig.class)
class InternalProgressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProgressService progressService;

    @MockBean
    private RewardOutboxService rewardOutboxService;

    private static final String BODY = """
            {
              "checkInId": "chk-9999",
              "userId": "usr-888",
              "tourId": "tour-101",
              "questId": "quest-201",
              "poiId": "poi-001",
              "verifiedAt": "2026-11-11T08:30:15Z",
              "earnedPoints": 50
            }
            """;

    private CheckInResponseData data() {
        return new CheckInResponseData(BigDecimal.valueOf(33.3), "COMPLETED",
                List.of("cnt-001-secret-audio"), false);
    }

    @Test
    void checkIn_new_returns201WithContractEnvelope() throws Exception {
        when(progressService.processCheckIn(any(), eq("idem-1")))
                .thenReturn(new ProgressService.CheckInResult(data(), List.of(), false));

        mockMvc.perform(post("/internal/v1/progress/check-in")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tourProgressPercent").value(33.3))
                .andExpect(jsonPath("$.data.questStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.data.unlockedContentIds[0]").value("cnt-001-secret-audio"))
                .andExpect(jsonPath("$.data.isTourCompleted").value(false))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void checkIn_replay_returns200() throws Exception {
        when(progressService.processCheckIn(any(), eq("idem-1")))
                .thenReturn(new ProgressService.CheckInResult(data(), List.of(), true));

        mockMvc.perform(post("/internal/v1/progress/check-in")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tourProgressPercent").value(33.3));
    }

    @Test
    void checkIn_missingIdempotencyKey_returns400() throws Exception {
        mockMvc.perform(post("/internal/v1/progress/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.error.path").value("/internal/v1/progress/check-in"));
    }

    @Test
    void checkIn_alreadyCompletedQuest_returns409() throws Exception {
        when(progressService.processCheckIn(any(), eq("idem-1")))
                .thenThrow(BusinessException.questAlreadyCompleted("quest-201"));

        mockMvc.perform(post("/internal/v1/progress/check-in")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("QUEST_ALREADY_COMPLETED"));
    }

    @Test
    void checkIn_invalidBody_returns400ValidationError() throws Exception {
        String invalidBody = """
                {
                  "checkInId": "chk-9999",
                  "tourId": "tour-101",
                  "questId": "quest-201",
                  "poiId": "poi-001",
                  "verifiedAt": "2026-11-11T08:30:15Z",
                  "earnedPoints": -5
                }
                """;

        mockMvc.perform(post("/internal/v1/progress/check-in")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details").isArray());
    }
}
