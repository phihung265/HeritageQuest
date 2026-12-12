package com.heritagequest.progress;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * HeritageQuest — Progress Service.
 *
 * <p>Phụ trách: tiến độ tour / nhiệm vụ, mở khóa nội dung, lịch sử trải nghiệm,
 * idempotency cho check-in và tích hợp Reward Service qua outbox + retry.
 *
 * <p>Cổng mặc định: 8083 (xem README.md — bản đồ cổng đề xuất cho cả hệ thống).
 */
@SpringBootApplication
@EnableFeignClients
@EnableScheduling
public class ProgressServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProgressServiceApplication.class, args);
    }
}
