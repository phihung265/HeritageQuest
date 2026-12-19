package com.heritagequest.tour.config;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.*;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.*;
@Configuration
public class OpenApiConfig {
 @Bean public OpenAPI tourOpenApi(){return new OpenAPI().info(new Info().title("HeritageQuest — Tour & Quest Service API").version("1.0.0")
  .description("Tour & Quest Service (phần Nguyễn Quang Huy, Huy làm thay): quản lý tour, nhiệm vụ, thứ tự quest, liên kết POI (chỉ lưu poiId), người tham gia. API Contract v1.0; Gateway inject X-User-Id/X-User-Role.")
  .license(new License().name("HeritageQuest — Nhóm 4")));}
 @Bean public OperationCustomizer headers(){return (op,h)->{op.addParametersItem(hp("X-User-Id","User ID Gateway inject"));op.addParametersItem(hp("X-User-Role","TOURIST/ORGANIZER/ADMIN"));op.addParametersItem(hp("Idempotency-Key","BẮT BUỘC với API ghi (POST/PUT/DELETE) — UUID v4 chống xử lý trùng"));return op;};}
 private Parameter hp(String n,String d){return new Parameter().in("header").name(n).description(d).required(false).schema(new StringSchema());}
}
