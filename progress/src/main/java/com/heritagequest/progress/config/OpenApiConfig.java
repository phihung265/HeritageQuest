package com.heritagequest.progress.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.Operation;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;

/**
 * Swagger/OpenAPI (springdoc). UI: {@code /swagger-ui.html}, JSON: {@code /v3/api-docs}.
 *
 * <p>Khai báo sẵn 2 header dùng chung của contract v1.0 (X-User-Id, X-User-Role)
 * và Idempotency-Key cho các API ghi, để test trực tiếp trên Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI progressOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("HeritageQuest — Progress Service API")
                        .version("1.0.0")
                        .description("""
                                Progress Service (Đào Danh Huy) — quản lý tiến độ tour, trạng thái nhiệm vụ,
                                mở khóa nội dung và lịch sử trải nghiệm.
                                Tuân thủ API Contract v1.0: envelope success/error chuẩn,
                                Gateway inject X-User-Id / X-User-Role, API ghi yêu cầu Idempotency-Key.
                                """)
                        .license(new License().name("HeritageQuest — Nhóm 4")));
    }

    /**
     * Tự động thêm 3 header của contract vào mọi operation trong Swagger UI.
     * (Người dùng vẫn có thể để trống khi gọi API nội bộ không cần user.)
     */
    @Bean
    public OperationCustomizer gatewayHeadersCustomizer() {
        return (Operation operation, HandlerMethod handlerMethod) -> {
            operation.addParametersItem(headerParam("X-User-Id",
                    "User ID do Gateway inject (bắt buộc với API public /api/v1/...)"));
            operation.addParametersItem(headerParam("X-User-Role",
                    "Role do Gateway inject: TOURIST / ORGANIZER / ADMIN"));
            if (handlerMethod.getMethod().getName().contains("checkIn")) {
                operation.addParametersItem(headerParam("Idempotency-Key",
                        "BẮT BUỘC với API ghi — UUID v4, dùng để chống xử lý trùng khi retry."));
            }
            return operation;
        };
    }

    private Parameter headerParam(String name, String description) {
        return new Parameter()
                .in("header")
                .name(name)
                .description(description)
                .required(false)
                .schema(new StringSchema());
    }
}
