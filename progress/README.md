# HeritageQuest — Progress Service

> **Phụ trách:** Đào Danh Huy — Nhóm 4
> **Stack:** Java 21 + Spring Boot 3.3.5 (Spring Web, Spring Data JPA, Spring Security) + SQL Server
> **Database logic:** `heritage_progress` (1 trong 5 DB riêng trên cùng 1 instance SQL Server)
> **Cổng mặc định:** `8083`

Service quản lý **tiến độ tour, trạng thái nhiệm vụ, mở khóa nội dung và lịch sử trải nghiệm** của người dùng trong hệ thống khám phá di sản văn hóa HeritageQuest. Tuân thủ **API Contract v1.0** (`docs/API_CONTRACT_V1.md` ở repo chung).

---

## ⚠ Giả định cần chốt với nhóm (đọc trước khi demo)

### 1. Endpoint trao thưởng của Reward Service — CHƯA CÓ TRONG CONTRACT v1.0
Contract v1.0 không định nghĩa endpoint grant của Reward Service. Progress Service hiện gọi theo **endpoint giả định**:

```
POST http://reward-service:8085/internal/v1/rewards/grant
```

Body giả định (xem `dto/RewardGrantRequest.java`):

```json
{
  "userId": "usr-888",
  "tourId": "tour-101",
  "questId": "quest-201",
  "checkInId": "chk-9999",
  "points": 50,
  "rewardType": "QUEST",
  "idempotencyKey": "idem-...:quest"
}
```

**Chủ Reward Service cần chốt endpoint này trước tuần ghép nối.** Nếu endpoint thật khác (đường dẫn, tên field, format response), chỉ cần sửa 2 chỗ: `client/RewardServiceClient.java` và `dto/RewardGrantRequest.java` — logic outbox/retry không đổi. Ngoài ra:
- Phần thưởng hoàn thành tour (`rewardType: TOUR`) hiện gửi `points: 0` — mức thưởng hoàn thành tour do Reward Service tự quyết theo quy tắc của họ.
- Khi Reward Service chưa chạy, các yêu cầu trao thưởng ở lại outbox trạng thái `PENDING`/`FAILED` và scheduler sẽ tự retry khi service lên — **không mất yêu cầu nào**.

### 2. Tổng số quest của tour — đề xuất đưa vào contract v1.1
Payload check-in (contract v1.0) không mang theo tổng số quest của tour, nên Progress Service dùng bảng `tour_quest_count` và endpoint nội bộ:

```
PUT /internal/v1/progress/tours/{tourId}/quest-count   { "totalQuests": 4 }
```

**Tour Service nên gọi API này mỗi khi số lượng quest của tour thay đổi.** Nếu chưa có tổng số quest (`total = 0`), phần trăm tour ở 0% và tour không tự hoàn thành — xem `ProgressService.computePercent`.

---

## Bản đồ cổng (đề xuất cho cả hệ thống)

| Service | Cổng |
|---|---|
| Gateway | 8080 |
| POI Content Service | 8081 |
| Tour & Quest Service | 8082 |
| **Progress Service** | **8083** |
| Check-in Service | 8084 |
| Reward Service | 8085 |

---

## Kiến trúc thư mục

```
progress-service/
├── pom.xml                          # Spring Boot 3.3.5, Java 21, Feign, springdoc, mssql-jdbc
├── mvnw / mvnw.cmd                  # Maven Wrapper — build không cần cài Maven
├── Dockerfile / docker-compose.yml
├── README.md / HUONG-DAN.md         # (file này + hướng dẫn chạy từng bước)
├── postman/                         # Collection v2.1 cho mọi endpoint
├── docs/
│   ├── SLIDES.md                    # Dàn ý + nội dung slide báo cáo
│   └── diagrams/                    # PlantUML: business-process, use-case, activity-checkin
└── src/
    ├── main/java/com/heritagequest/progress/
    │   ├── ProgressServiceApplication.java
    │   ├── config/      # SecurityConfig, GatewayHeadersFilter, UserContext, RewardFeignConfig, OpenApiConfig
    │   ├── common/      # ApiResponse, ApiErrorResponse, BusinessException, GlobalExceptionHandler
    │   ├── controller/  # InternalProgressController, PublicProgressController
    │   ├── dto/         # CheckInRequest/Response, TourProgressDto, ..., RewardGrantRequest
    │   ├── entity/      # 8 entity JPA (khớp schema.sql)
    │   ├── enums/       # QuestStatus, TourStatus, TriggerType, EventType, OutboxStatus, RewardType
    │   ├── repository/  # 8 Spring Data JPA repository
    │   ├── client/      # RewardServiceClient (OpenFeign)
    │   └── service/     # ProgressService (luồng check-in), RewardOutboxService (retry)
    ├── main/resources/
    │   ├── application.properties / application-local.properties
    │   ├── schema.sql / data.sql   # chạy bằng tay trong SSMS (ddl-auto=validate)
    │   └── static/                 # Giao diện Tourist (index.html, app.js, styles.css)
    └── test/java/...                # Unit test: ProgressServiceTest, RewardOutboxServiceTest,
                                     #   InternalProgressControllerTest, PublicProgressControllerTest
```

---

## Database — `heritage_progress` (8 bảng)

| Bảng | Mục đích |
|---|---|
| `user_tour_progress` | Tiến độ tổng của user trong tour (% hoàn thành, trạng thái) — UNIQUE(user, tour) |
| `quest_progress` | Trạng thái từng nhiệm vụ: NOT_STARTED → IN_PROGRESS → COMPLETED — UNIQUE(user, tour, quest) |
| `content_unlocks` | Nội dung đã mở khóa cho user — UNIQUE(user, content) |
| `content_unlock_rules` | Quy tắc mở khóa (cấu hình, không hard-code): theo quest / theo tour |
| `processed_checkins` | Idempotency: lưu `Idempotency-Key` + response JSON để replay |
| `experience_history` | Lịch sử trải nghiệm (append-only) |
| `reward_outbox` | Hàng đợi gửi yêu cầu trao thưởng: PENDING / SENT / FAILED / DEAD |
| `tour_quest_count` | Tổng số quest mỗi tour (phục vụ tính %) |

Không có foreign key xuyên database — chỉ lưu ID của service khác dạng String (nguyên tắc contract mục 5).

---

## API

### Internal (service-to-service, Gateway chặn từ Internet)

| Method & Path | Mô tả |
|---|---|
| `POST /internal/v1/progress/check-in` | **Endpoint của Huy (contract 4.3).** Header `Idempotency-Key` bắt buộc. Body `{checkInId, userId, tourId, questId, poiId, verifiedAt, earnedPoints}`. Trả `201` (mới) / `200` (replay trùng key) với `data: {tourProgressPercent, questStatus, unlockedContentIds, isTourCompleted}`. Quest đã COMPLETED với mã check-in khác → `409`. |
| `PUT /internal/v1/progress/tours/{tourId}/quest-count` | Tour Service cập nhật tổng số quest của tour. |
| `POST /internal/v1/progress/reward-outbox/{id}/retry` | Retry tay một yêu cầu trao thưởng (kể cả DEAD). |

### Public (Tourist qua Gateway — đọc user từ header `X-User-Id`)

| Method & Path | Mô tả |
|---|---|
| `GET /api/v1/progress/tours` | Danh sách tiến độ các tour của user |
| `GET /api/v1/progress/tours/{tourId}` | Chi tiết tour + trạng thái từng nhiệm vụ |
| `GET /api/v1/progress/unlocked-content?tourId=` | Nội dung đã mở khóa |
| `GET /api/v1/progress/history?tourId=&page=&size=` | Lịch sử trải nghiệm, phân trang (mới nhất trước) |

Mọi response dùng envelope contract: thành công `{success:true, data, message, timestamp}`, lỗi `{success:false, error:{code, message, details, timestamp, path}}`.

---

## Luồng check-in (tóm tắt)

```
Check-in Service (đã xác thực 7 tiêu chí)
  → POST /internal/v1/progress/check-in + Idempotency-Key
  → validate body
  → trùng key? → trả response đã lưu (200), dừng
  → quest đã COMPLETED? → 409, dừng
  → quest = COMPLETED, cộng điểm (1 transaction)
  → tính lại % tour (completed / total * 100, 1 chữ số thập phân)
  → áp quy tắc mở khóa (theo quest, rồi theo tour nếu hoàn thành tour)
  → ghi lịch sử trải nghiệm
  → tạo outbox trao thưởng (QUEST, + TOUR nếu hoàn thành tour)
  → lưu processed_checkins để replay
  → gửi ngay outbox sang Reward Service (Feign, connect 3s / read 5s)
  → lỗi → FAILED, scheduler retry sau (backoff 1p → 5p → 15p → 1h, tối đa 5 lần → DEAD)
```

Chi tiết đầy đủ: `docs/diagrams/activity-checkin.puml`, `docs/diagrams/business-process.puml`.

---

## Chạy local (tóm tắt — chi tiết từng bước trong HUONG-DAN.md)

```powershell
# 1. SSMS: chạy schema.sql rồi data.sql vào SQL Server local (database heritage_progress)
# 2. Sửa application-local.properties: mật khẩu sa + chọn Cách 1 (cổng 1433) hoặc Cách 2 (SQLEXPRESS)
# 3. Terminal (thư mục progress-service):
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
# 4. Trình duyệt: http://localhost:8083/swagger-ui.html  (Swagger)
#              http://localhost:8083/                  (Giao diện Tourist, user demo usr-888)
```

Chạy test: `.\mvnw.cmd test`

## Docker

```powershell
docker compose up --build
```

Biến môi trường: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REWARD_SERVICE_URL`.
Lưu ý: SQL Server chạy ngoài container (máy Huy đã có sẵn) — trỏ `DB_URL` tới host chứa SQL Server; trong Docker Desktop dùng `host.docker.internal` thay cho `localhost`.

---

## Dữ liệu demo (seed trong data.sql)

- **tour-101** "Khám phá Văn Miếu – Quốc Tử Giám" — 4 quest:
  - quest-201 Khuê Văn Các (poi-001, 50 điểm) → mở `cnt-001-secret-audio`
  - quest-202 Nhà Bia Tiến sĩ (poi-002, 40 điểm) → mở `cnt-002-audio-bia-tien-si`
  - quest-203 Văn Miếu Môn (poi-003, 40 điểm) → mở `cnt-003-anh-van-mieu-xua`
  - quest-204 Khu Thái Học (poi-004, 50 điểm) → mở `cnt-004-audio-khu-thai-hoc`
  - Hoàn thành tour → mở `cnt-101-chung-nhan-van-mieu`
- **tour-102** "Hoàng thành Thăng Long" — 3 quest; **tour-103** "Chùa Một Cột" — 2 quest.
- User demo **usr-888** đã hoàn thành quest-201 (chk-9999, 25.0%, đã mở cnt-001) — đúng ví dụ trong contract.
