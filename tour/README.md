# HeritageQuest — Tour & Quest Service

Phần của Nguyễn Quang Huy (Tour & Quest Service), Đào Danh Huy làm thay để nhóm không bị chặn.
Java 21 + Spring Boot 3.3.5 + SQL Server, DB logic `heritage_tour`, cổng **8082**
(Gateway 8080 | POI 8081 | **Tour 8082** | Progress 8083 | Check-in 8084 | Reward 8085).
Thư mục trong repo chung đặt tên `tour/` cho khớp `checkin/`, `gateway/`, `progress/`.

## Chức năng
- DB: `tours`, `quests`, `tour_participants`, `tour_pois` (liên kết tour–POI, chỉ lưu `poi_id`, không FK/JOIN chéo DB).
- Tourist: danh sách tour đã xuất bản, chi tiết, nhiệm vụ theo thứ tự, tham gia tour, tour của tôi.
- Admin/Organizer: tạo/sửa/xóa/lưu trữ tour, xuất bản/gỡ xuất bản, tạo/sửa/xóa nhiệm vụ,
  sắp xếp thứ tự nhiệm vụ, liên kết/bỏ liên kết POI.
- Internal (contract v1.0): verify quest thuộc tour + user đã tham gia; kiểm tra tham gia; quest-count.
- Khi quest/tour xuất bản thay đổi, service báo Progress Service
  `PUT /internal/v1/progress/tours/{tourId}/quest-count` (best-effort, lỗi chỉ log).
- Giao diện web tại `/` (tab Khách tham quan / Quản trị), Swagger tại `/swagger-ui.html`,
  Postman: `postman/HeritageQuest-Tour-Service.postman_collection.json`.
- Seed: tour-101 Văn Miếu (quest-201..204, poi-001..004, khớp Progress seed),
  tour-102 Hoàng thành Thăng Long (quest-211..213), usr-888 đã tham gia tour-101.

## API chính
| Method | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/v1/tours` | Tour PUBLISHED |
| GET | `/api/v1/tours/{id}` , `/api/v1/tours/{id}/quests` | Chi tiết + nhiệm vụ |
| POST | `/api/v1/tours/{id}/join` | Cần `X-User-Id`; gọi lại không tạo trùng |
| GET | `/api/v1/tours/mine` | Tour user đã tham gia |
| GET/POST | `/api/v1/admin/tours` | Tất cả tour / tạo tour DRAFT |
| PUT/DELETE | `/api/v1/admin/tours/{id}` | Sửa / xóa (chưa có participant) |
| POST | `/api/v1/admin/tours/{id}/publish\|unpublish\|archive` | Trạng thái tour |
| GET/POST | `/api/v1/admin/tours/{id}/quests` | Nhiệm vụ |
| PUT/DELETE | `/api/v1/admin/tours/{id}/quests/{questId}` | Sửa / xóa nhiệm vụ |
| PUT | `/api/v1/admin/tours/{id}/quests/reorder` | Body `{questIds:[...]}` thứ tự 1..n |
| POST/DELETE | `/api/v1/admin/tours/{id}/pois[/{poiId}]` | Liên kết POI |
| GET | `/internal/v1/tours/{tourId}/quests/{questId}/verify?userId=` | Contract v1.0 mục 4 API 2 |
| GET | `/internal/v1/tours/{tourId}/participants/{userId}` | Đã tham gia chưa |
| GET | `/internal/v1/tours/{tourId}/quest-count` | `{tourId,totalQuests}` cho Progress |

Envelope success/error đúng API Contract v1.0 (`error:{code,message,details,timestamp,path}`).
Mọi API ghi (join, tạo/sửa/xuất bản tour, quest, POI link, xóa) **bắt buộc header `Idempotency-Key`**
(thiếu → 400; key đã dùng cho cùng endpoint → 409 `IDEMPOTENCY_KEY_REUSED`, riêng join retry cùng key vẫn trả kết quả tham gia; key lưu ở bảng `idempotency_keys`). Gateway verify JWT và inject
`X-User-Id`/`X-User-Role`; service không verify lại JWT. Admin yêu cầu role
ADMIN/ORGANIZER nếu header role có mặt; chạy local không qua Gateway (không header)
thì cho qua để demo.

## Chạy local
Xem `HUONG-DAN.md`. Tóm tắt: chạy `schema.sql` + `data.sql` trong SSMS,
copy `application-local.properties.example` thành `application-local.properties`
(điền mật khẩu SQL Server của bạn, file này đã gitignore), rồi
`.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`, mở http://localhost:8082/

## Tích hợp compose của nhóm (đề xuất cho Hùng)
Thêm service `tour` build `./tour`, cổng 8082, DB `heritage_tour` (cấp mật khẩu qua
`scripts/setup.ps1` + `db-init` như các service khác), biến `PROGRESS_SERVICE_URL=http://progress:8083`.
Check-in Service gọi verify tại `http://tour:8082/internal/v1/tours/{tourId}/quests/{questId}/verify?userId=...`.

## Giả định cần nhóm xác nhận
1. Cổng 8082 + tên thư mục/service `tour` (theo bản đồ cổng trong Progress README).
2. Quest-count: Tour chủ động báo Progress qua PUT đã có sẵn ở Progress (đề xuất contract v1.1),
   đồng thời expose GET quest-count để Progress tự lấy khi cần.
3. Điểm quest seed khớp Progress seed (50/40/40/50); POI id theo seed Progress, chờ POI Service xác nhận.
