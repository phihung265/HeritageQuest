package com.heritagequest.progress.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.heritagequest.progress.common.ApiResponse;
import com.heritagequest.progress.config.RewardFeignConfig;
import com.heritagequest.progress.dto.RewardGrantRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Gọi sang Reward Service để yêu cầu trao thưởng.
 *
 * <p><b>⚠ GIẢ ĐỊNH CHƯA CÓ TRONG CONTRACT v1.0:</b> endpoint
 * {@code POST /internal/v1/rewards/grant} và payload {@link RewardGrantRequest}
 * là do Progress Service tự đề xuất. Chủ Reward Service cần chốt endpoint này
 * trước tuần ghép nối (xem README.md — mục "Giả định cần chốt").
 *
 * <p>URL cấu hình qua {@code heritage.reward-service.url}
 * (mặc định {@code http://reward-service:8085} — tên service trong mạng Docker).
 */
@FeignClient(name = "reward-service",
        url = "${heritage.reward-service.url:http://reward-service:8085}",
        configuration = RewardFeignConfig.class)
public interface RewardServiceClient {

    /**
     * Cấp thưởng. Header {@code Idempotency-Key} là bắt buộc theo API
     * Contract v1.0 cho lệnh cấp Reward: gửi cùng một key ở mọi lần retry
     * để Reward Service nhận diện request trùng và không cấp thưởng hai lần.
     * Trường {@code idempotencyKey} trong body vẫn giữ tạm thời cho tới khi
     * chủ Reward Service chốt bỏ hay giữ (hai giá trị luôn giống nhau).
     */
    @PostMapping(value = "/internal/v1/rewards/grant", consumes = "application/json")
    ApiResponse<JsonNode> grantReward(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody RewardGrantRequest request);
}
