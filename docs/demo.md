# Demo bản tích hợp

[Phân vai, thời lượng và câu hỏi phản biện](defense.md). Dùng project thử riêng cho các thao tác ghi hoặc ngắt dịch vụ.

Có thể mở [website chính](https://hanoi.heritagequest-vn.workers.dev) để giới thiệu bản đồ và đăng nhập từ xa. Để trình bày kiến trúc và mô phỏng GPS, dùng Docker. [Bản Sites](https://heritagequest-hanoi.hiro-hazakur-5097.chatgpt.site) chỉ minh họa trải nghiệm du khách trên Workers và D1.

1. Chạy `./scripts/deploy-web.ps1`. Dùng `docker ps --filter label=com.docker.compose.project=heritagequest-web --format "{{.Names}}"` để chỉ ra năm dịch vụ nghiệp vụ và ba thành phần dùng chung. Mở http://localhost:5180. Chọn **Hành trình**, mở **Văn Miếu – Quốc Tử Giám** và chọn **Vào trải nghiệm**. Trong tab Network, kiểm tra `POST /api/v1/auth/guest` do Gateway xử lý. Tránh trình chiếu token hoặc cookie.
2. Chọn Văn Miếu và **Tham gia hành trình**. Chọn thử chặng 2 để thấy yêu cầu quay về chặng 1.
3. Chọn **Bản đồ → Giả lập vị trí**. Kéo ghim ra ngoài vòng tròn rồi chọn lại Khuê Văn Các. Quan sát nhãn trong và ngoài vùng. Khi trình diễn, không ghi lượt thăm. Để tiếp tục bước 4, chọn **Về GPS thật** và check-in tại di tích hoặc chạy kịch bản GPS trình duyệt trên DB thử theo [hướng dẫn](acceptance.md).
4. Chờ chặng đầu được đánh dấu hoàn thành. Xem bài đọc, huy hiệu và 50 điểm. Chọn **Lịch sử tour** để đối chiếu sự kiện. Nhấn **Đến chặng tiếp theo** và hoàn thành 3 chặng còn lại. Tổng điểm Văn Miếu là 180.
5. Chuyển sang tour khác rồi quay lại kiểm tra trạng thái đã lưu. Lưu phiên khách bằng cách đăng ký, đăng xuất và đăng nhập bằng tài khoản đã cấp quyền ADMIN để xem chức năng quản lý POI.
6. Dùng `./scripts/test-journey.ps1 -BaseUrl http://127.0.0.1:15183` trên project thử để kiểm tra tự động cả ba tour. Bộ dữ liệu ban đầu có 9 chặng và 3 huy hiệu.

## Kịch bản Postman 12 bước với Tour và Progress giả lập

1. Từ checkout mới, chạy `./scripts/setup.ps1`. Giữ file .env cục bộ cho các lần chạy tiếp theo.
2. Chạy `docker compose up -d --build`. Kiểm tra `docker compose ps -a` thấy SQL healthy và db-init thoát 0.
3. Mở Postman, import `postman/HeritageQuest.postman_collection.json`. Dùng baseUrl mặc định http://localhost:8080.
4. Tạo ba token bằng `./scripts/token.ps1 -UserId ('demo-'+[guid]::NewGuid())`, `./scripts/token.ps1 -UserId guest` và `./scripts/token.ps1 -Role ORGANIZER`. Đặt lần lượt vào biến local token, guestToken, organizerToken của collection. Mỗi lượt demo dùng user mới.
5. Chạy hai request JWT và vai trò. Quan sát envelope 401 và 403 của Gateway.
6. Chạy hai request chưa tham gia tour và quest không hoạt động. Kiểm tra code do Check-in trả về.
7. Chạy POI không hoạt động, ngoài vùng, sai số cao và tọa độ cũ. Request ngoài vùng trả chi tiết khoảng cách và bán kính.
8. Chạy request hợp lệ. Lưu checkInId từ phản hồi 201. Kiểm tra POST trong `docker compose logs --tail 5 progress-fixture`.
9. Chạy Replay ngay trong cùng collection. So sánh cả timestamp và checkInId. Chạy hai request cuối để thấy 409 khi đổi payload hoặc dùng key mới cho quest đã hoàn thành.
10. Chạy `./scripts/test-recovery.ps1`. Script tắt riêng Progress stub, gửi check-in bằng user mới, kiểm tra PENDING, bật lại stub rồi kiểm tra SYNCED và đúng một receipt theo ID.
11. Mở http://localhost:5173 và chọn Vào trải nghiệm. Bản đồ có **Giả lập vị trí** để tập thử. Với GPS thiết bị, chọn **Lấy vị trí** để gửi mẫu thật. Kiểm tra mã 422 và 201 bằng scripts/test-web.cjs trên stack thử.
12. Chạy lại kịch bản tích hợp phía trên trên cổng 5180 để đối chiếu với dịch vụ thật.

## Bảy tình huống nghiệp vụ

| Tình huống | Dữ liệu fixture hoặc thao tác | HTTP và mã |
|---|---|---|
| Chưa tham gia | sub = guest | 403 NOT_PARTICIPANT |
| Nhiệm vụ không hợp lệ | quest-202 | 422 INVALID_QUEST |
| POI tạm ngừng | quest-203 tham chiếu poi-maintenance | 422 POI_INACTIVE |
| Ngoài bán kính | latitude = 22 | 422 GEOFENCE_OUT_OF_RANGE |
| Sai số GPS lớn | accuracy = 120 | 422 GPS_INACCURATE |
| Tọa độ hết hạn | capturedAt cách đây 5 phút | 422 INVALID_TIME |
| Nhiệm vụ đã xong | User vừa check-in, gửi key mới | 409 QUEST_COMPLETED |

Trong Collection Runner, chạy toàn bộ theo thứ tự mặc định để tạo biến replay chính xác. Fixture chỉ mô phỏng dữ liệu của tour-101. Mô phỏng tọa độ phục vụ demo không chứng minh thiết bị thực sự ở di tích.
