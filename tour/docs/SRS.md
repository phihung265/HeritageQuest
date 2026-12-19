# SRS — Tour & Quest Service (HeritageQuest)

## 1. Phạm vi
Service quản lý tour tham quan, nhiệm vụ, thứ tự nhiệm vụ, liên kết POI và người
tham gia; cung cấp API nội bộ xác minh cho Check-in Service và tổng số nhiệm vụ
cho Progress Service. Ngoài phạm vi: nội dung POI, xác thực GPS, tiến độ, thưởng.

## 2. Tác nhân
Khách tham quan (TOURIST), quản trị/ban tổ chức (ADMIN/ORGANIZER), Check-in
Service, Progress Service. Xác thực JWT do Gateway đảm nhiệm, service đọc
`X-User-Id`/`X-User-Role`.

## 3. Yêu cầu chức năng
- FR1 Tạo/sửa/xóa/lưu trữ tour; trạng thái DRAFT → PUBLISHED → ARCHIVED.
- FR2 Xuất bản chỉ khi tour có ít nhất một nhiệm vụ ACTIVE.
- FR3 Tạo/sửa/xóa nhiệm vụ thuộc tour; mỗi nhiệm vụ gắn một `poiId`, điểm, thứ tự.
- FR4 Sắp xếp lại thứ tự nhiệm vụ trong tour (1..n, không trùng).
- FR5 Liên kết/bỏ liên kết POI vào tour (chỉ lưu poiId).
- FR6 Khách xem tour đã xuất bản, chi tiết, danh sách nhiệm vụ theo thứ tự.
- FR7 Khách tham gia tour đã xuất bản; tham gia lại không tạo bản ghi trùng.
- FR8 API nội bộ verify: quest thuộc tour, user đã tham gia, trả poiId/thứ tự/điểm;
  quest không thuộc tour → 404, user chưa tham gia → 403.
- FR9 API nội bộ kiểm tra user đã tham gia tour.
- FR10 API nội bộ quest-count và chủ động báo Progress khi số nhiệm vụ thay đổi.

## 4. Dữ liệu
Bảng `tours`, `quests` (FK tới tours trong cùng DB), `tour_participants`,
`tour_pois`. `poi_id`, `user_id` là ID của service khác, không FK chéo DB.
Seed: tour-101 Văn Miếu 4 nhiệm vụ, tour-102 Hoàng thành 3 nhiệm vụ.

## 5. Yêu cầu phi chức năng
Envelope response/error theo API Contract v1.0; validation đầu vào; Swagger/OpenAPI;
Postman collection; unit test cho nghiệp vụ chính; không lưu mật khẩu thật trong
repo (file local gitignore, biến môi trường khi chạy Docker).

## 6. Giả định
Cổng 8082, DB `heritage_tour`; điểm/POI seed khớp Progress Service, chờ POI
Service xác nhận; quest-count theo đề xuất contract v1.1.
