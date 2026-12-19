package com.heritagequest.reward_service;

import com.heritagequest.reward_service.api.RewardModels.GrantRequest;
import com.heritagequest.reward_service.service.RewardService;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RewardApiTests {
    private static final String GRANT = "/internal/v1/rewards/grant";
    private static final String BASE = "/api/v1/rewards";
    private static final String ADMIN = BASE + "/admin/badges";

    @Autowired MockMvc mvc;
    @Autowired RewardService service;

    @Test
    void retryReturnsSameReceiptWithoutAddingPointsOrBadge() throws Exception {
        var key = UUID.randomUUID();
        String body = grantBody("rw01", "tour-rw01", "q1", 50, false);
        grant(key, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.awardedBadgeCodes[0]").value("FIRST_DISCOVERY"));
        grant(key, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.awardedBadgeCodes[0]").value("FIRST_DISCOVERY"));
        grant(key, grantBody("rw01", "tour-rw01", "q1", 100, false))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_CONFLICT"));
        grant(UUID.randomUUID(), body).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("REWARD_ALREADY_GRANTED"));
        grant(UUID.randomUUID(), body.replace("chk-rw01-tour-rw01-q1", "replacement-check-in"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("REWARD_ALREADY_GRANTED"));
        mvc.perform(get(BASE + "/me").header("X-User-Id", "rw01"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalPoints").value(50))
                .andExpect(jsonPath("$.data.badges.length()").value(1));
    }

    @Test
    void simultaneousRetriesShareReceiptAndOnlyOneTransactionIsCreated() throws Exception {
        var key = UUID.randomUUID();
        var request = new GrantRequest("race-check-in", "race-user", "race-tour", "q1", 50, false);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var tasks = java.util.stream.IntStream.range(0, 2).mapToObj(index -> executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent test did not start");
                }
                return service.grant(key, request);
            })).toList();
            start.countDown();
            var first = tasks.get(0).get(10, TimeUnit.SECONDS);
            var second = tasks.get(1).get(10, TimeUnit.SECONDS);
            assertThat(first.created()).isNotEqualTo(second.created());
            assertThat(first.receipt()).isEqualTo(second.receipt());
        }
        assertThat(service.summary("race-user").totalPoints()).isEqualTo(50);
    }

    @Test
    void leaderboardUsesOnlyMatchingTourAndGivesTiesSameRank() throws Exception {
        grant(UUID.randomUUID(), grantBody("rank-a", "main-tour", "q1", 70, false)).andExpect(status().isCreated());
        grant(UUID.randomUUID(), grantBody("rank-b", "main-tour", "q1", 70, false)).andExpect(status().isCreated());
        grant(UUID.randomUUID(), grantBody("rank-c", "main-tour", "q1", 30, false)).andExpect(status().isCreated());
        grant(UUID.randomUUID(), grantBody("rank-c", "other-tour", "q2", 100, false)).andExpect(status().isCreated());

        mvc.perform(get(BASE + "/tours/main-tour/leaderboard").header("X-User-Id", "rank-a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].userId").value("rank-a"))
                .andExpect(jsonPath("$.data[1].userId").value("rank-b"))
                .andExpect(jsonPath("$.data[1].rank").value(1))
                .andExpect(jsonPath("$.data[2].rank").value(3))
                .andExpect(jsonPath("$.data[2].points").value(30));
    }

    @Test
    void awardsExplorerAndMasterWhenConditionsAreReached() throws Exception {
        for (int quest = 1; quest <= 2; quest++) {
            grant(UUID.randomUUID(), grantBody("explorer", "tour-e", "q" + quest, 20, false))
                    .andExpect(status().isCreated());
        }
        grant(UUID.randomUUID(), grantBody("explorer", "tour-e", "q3", 20, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.awardedBadgeCodes[0]").value("HERITAGE_EXPLORER"))
                .andExpect(jsonPath("$.data.awardedBadgeCodes[1]").value("MASTER_EXPLORER"));
        mvc.perform(get(BASE + "/me").header("X-User-Id", "explorer"))
                .andExpect(jsonPath("$.data.badges.length()").value(3));
    }

    @Test
    void validatesRequestsAndUsesContractErrorEnvelope() throws Exception {
        var body = grantBody("invalid", "tour-invalid", "q1", 50, false);
        mvc.perform(post(GRANT).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_IDEMPOTENCY_KEY"))
                .andExpect(jsonPath("$.error.details").isArray()).andExpect(jsonPath("$.error.path").value(GRANT));
        grant(UUID.randomUUID(), grantBody("invalid", "tour-invalid", "q1", -1, false))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].field").value("earnedPoints"));
        mvc.perform(get(BASE + "/me")).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE + "/tours/main-tour/leaderboard").header("X-User-Id", "rank-a")
                .param("limit", "bad")).andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminCanManageBadgesAndDeactivationKeepsCatalogRow() throws Exception {
        String body = """
                {"code":"DEMO","name":"Huy hiệu Khám phá","description":"Khám phá di sản",
                 "rule":"QUEST_COUNT","threshold":99,"active":true}
                """;
        mvc.perform(post(ADMIN).header("X-User-Id", "tourist").header("X-User-Role", "TOURIST")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).header("X-User-Id", "admin").header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(put(ADMIN + "/DEMO").header("X-User-Id", "admin").header("X-User-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content(body.replace("true", "false")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.active").value(false));
        var badge = service.badgeCatalog().stream().filter(item -> item.code().equals("DEMO")).findFirst().orElseThrow();
        assertThat(badge.name()).isEqualTo("Huy hiệu Khám phá");
        assertThat(badge.description()).isEqualTo("Khám phá di sản");
    }

    @Test
    void acceptsUserIdUpToGatewayLimit() throws Exception {
        var userId = "u".repeat(128);
        var body = """
                {"checkInId":"chk-long-user","userId":"%s","tourId":"long-id-tour","questId":"q1",
                 "earnedPoints":25,"isTourCompleted":false}
                """.formatted(userId);

        grant(UUID.randomUUID(), body.replace(userId, userId + "u")).andExpect(status().isBadRequest());
        grant(UUID.randomUUID(), body).andExpect(status().isCreated());
        mvc.perform(get(BASE + "/me").header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(userId))
                .andExpect(jsonPath("$.data.totalPoints").value(25))
                .andExpect(jsonPath("$.data.badges.length()").value(1));
        mvc.perform(get(BASE + "/me").header("X-User-Id", userId + "u")).andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsLongTourAndQuestIdsForRewardAndLeaderboard() throws Exception {
        String tourId = "t".repeat(128);
        String questId = "q".repeat(128);
        String body = """
                {"checkInId":"long-tour-check-in","userId":"long-tour-user","tourId":"%s",
                 "questId":"%s","earnedPoints":50,"isTourCompleted":false}
                """.formatted(tourId, questId);

        grant(UUID.randomUUID(), body.replace(tourId, tourId + "t")).andExpect(status().isBadRequest());
        grant(UUID.randomUUID(), body.replace(questId, questId + "q")).andExpect(status().isBadRequest());
        grant(UUID.randomUUID(), body).andExpect(status().isCreated());
        mvc.perform(get(BASE + "/tours/" + tourId + "/leaderboard").header("X-User-Id", "long-tour-user"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].points").value(50));
    }

    @Test
    void publishesOpenApiDocumentation() throws Exception {
        var grantDoc = "$.paths['" + GRANT + "'].post";
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath(grantDoc + ".parameters[0].name").value("Idempotency-Key"))
                .andExpect(jsonPath(grantDoc + ".parameters[0].required").value(true))
                .andExpect(jsonPath(grantDoc + ".responses['200']").exists())
                .andExpect(jsonPath(grantDoc + ".responses['201']").exists())
                .andExpect(jsonPath(grantDoc + ".responses['400']").exists())
                .andExpect(jsonPath(grantDoc + ".responses['409']").exists());
    }

    @Test
    void rejectsFractionalPointsBeforeRecordingReward() throws Exception {
        var body = grantBody("fraction", "tour", "q1", 50, false);
        var key = UUID.randomUUID();
        grant(key, body.replace("\"earnedPoints\":50", "\"earnedPoints\":3.9")).andExpect(status().isBadRequest());
        grant(key, body).andExpect(status().isCreated());
        assertThat(service.summary("fraction").totalPoints()).isEqualTo(50);
    }

    @Test
    void returnsHttpClientErrorsInContractEnvelope() throws Exception {
        mvc.perform(post(BASE + "/me")).andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow")).andExpect(jsonPath("$.error.code").value("HTTP_405"));
        mvc.perform(post(GRANT).contentType(MediaType.TEXT_PLAIN).content("invalid"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.error.code").value("HTTP_415"));
    }

    @Test
    void caseDistinctUsersHaveIndependentPointsBadgesAndRankings() throws Exception {
        grant(UUID.randomUUID(), grantBody("Case-A", "case-tour", "q1", 50, false)).andExpect(status().isCreated());
        grant(UUID.randomUUID(), grantBody("case-a", "case-tour", "q1", 17, false)).andExpect(status().isCreated());
        assertThat(service.summary("Case-A").totalPoints()).isEqualTo(50);
        assertThat(service.summary("case-a").totalPoints()).isEqualTo(17);
        assertThat(service.summary("case-a").badges()).hasSize(1);
        assertThat(service.leaderboard("case-tour", 10)).hasSize(2);
    }

    private ResultActions grant(UUID key, String body) throws Exception {
        return mvc.perform(post(GRANT).header("Idempotency-Key", key.toString())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String grantBody(String user, String tour, String quest, int points, boolean tourCompleted) {
        return """
                {"checkInId":"chk-%s-%s-%s","userId":"%s","tourId":"%s","questId":"%s",
                 "earnedPoints":%d,"isTourCompleted":%b}
                """.formatted(user, tour, quest, user, tour, quest, points, tourCompleted);
    }
}
