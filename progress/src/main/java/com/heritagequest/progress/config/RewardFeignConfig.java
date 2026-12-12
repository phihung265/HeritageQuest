package com.heritagequest.progress.config;

import feign.Request;
import feign.Retryer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Cấu hình timeout cho Feign client gọi Reward Service.
 *
 * <p>Connect timeout 3s / read timeout 5s (theo yêu cầu nhiệm vụ).
 * Không retry ở tầng Feign ({@link Retryer#NEVER_RETRY}) — việc retry do
 * bảng outbox + scheduler đảm nhiệm, để mỗi lần thử đều được ghi lại.
 */
@Configuration
public class RewardFeignConfig {

    @Bean
    public Request.Options feignOptions() {
        return new Request.Options(3, TimeUnit.SECONDS, 5, TimeUnit.SECONDS, true);
    }

    @Bean
    public Retryer feignRetryer() {
        return Retryer.NEVER_RETRY;
    }
}
