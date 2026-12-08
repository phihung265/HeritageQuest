# Kịch bản demo 12 bước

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
11. Mở http://localhost:5173 bằng JWT Tourist mới. Trong **GPS giả lập**, chọn **Ngoài vùng → Check-in** để thấy 422, sau đó chọn **Trong vùng → Check-in** để nhận 201. Dùng **Lấy vị trí** để thử GPS thiết bị. Đặt DEMO_GPS=false và build lại web để ẩn lựa chọn giả lập.
12. Đối chiếu kiến trúc với phần bàn giao thực tế. Khi đủ bốn service thật, đổi bốn URL, dùng dữ liệu do nhóm cung cấp, xác nhận tiến độ/mở khóa và một giao dịch thưởng bằng API của từng chủ service. Chạy lại bước 5–11 trên bộ dữ liệu tương thích.

## Bảy tình huống nghiệp vụ

| Tình huống | Dữ liệu fixture hoặc thao tác | HTTP và mã |
|---|---|---|
| Chưa tham gia | sub = guest | 403 NOT_PARTICIPANT |
| Nhiệm vụ không hợp lệ | quest-202 | 422 INVALID_QUEST |
| POI tạm ngừng | quest-203 tham chiếu poi-002 | 422 POI_INACTIVE |
| Ngoài bán kính | latitude = 22 | 422 GEOFENCE_OUT_OF_RANGE |
| Sai số GPS lớn | accuracy = 120 | 422 GPS_INACCURATE |
| Tọa độ hết hạn | capturedAt cách đây 5 phút | 422 INVALID_TIME |
| Nhiệm vụ đã xong | User vừa check-in, gửi key mới | 409 QUEST_COMPLETED |

Trong Collection Runner, chạy toàn bộ theo thứ tự mặc định để tạo biến replay chính xác. Fixture chỉ mô phỏng dữ liệu của tour-101. Mô phỏng tọa độ phục vụ demo không chứng minh thiết bị thực sự ở di tích.
