# POI Content và Tour & Quest

Chạy `./scripts/deploy-web.ps1` tại thư mục gốc và mở [HeritageQuest](http://localhost:5180). Hai container cùng build từ [catalog](../catalog). Spring chỉ nạp controller của profile được chọn. Mỗi container nhận đúng mật khẩu của mình. Hai service không truy vấn cơ sở dữ liệu của nhau.

| Profile | Docker DNS | Cơ sở dữ liệu | Quyền SQL |
|---|---|---|---|
| poi | http://poi:8081 | HQ_POIContent | hq_poi đọc, tạo, sửa Pois |
| tour | http://tour:8082 | HQ_TourQuest | hq_tour đọc Tours, Quests và đọc, thêm TourParticipants |

Các script [poi.sql](../infra/sql/poi.sql) và [tour.sql](../infra/sql/tour.sql) chạy khi db-init khởi động. Dữ liệu mẫu chỉ được thêm nếu thiếu mã. Chạy lại sẽ giữ thay đổi của biên tập viên. Giữ file `.env` đi cùng volume. Không đưa mật khẩu, token hay file `.env` lên Git.

## Dữ liệu demo

| Tour | Quest | POI | Điểm |
|---|---|---|---|
| tour-101 | quest-201 | poi-001 · Khuê Văn Các | 50 |
| tour-101 | quest-202 | poi-002 · Nhà bia Tiến sĩ | 40 |
| tour-101 | quest-203 | poi-003 · Văn Miếu Môn | 40 |
| tour-101 | quest-204 | poi-004 · Khu Thái Học | 50 |
| tour-102 | quest-211 | poi-011 · Điện Kính Thiên | 50 |
| tour-102 | quest-212 | poi-012 · Cột cờ Hà Nội | 40 |
| tour-102 | quest-213 | poi-013 · Hậu Lâu | 50 |
| tour-103 | quest-221 | poi-021 · Chùa Một Cột | 50 |
| tour-103 | quest-222 | poi-022 · Tháp đá | 40 |

Tọa độ là dữ liệu thử. Khuê Văn Các giữ nguyên cặp 21.0278, 105.8355 và bán kính 50 m theo hợp đồng API v1. Cần đo lại tại điểm thật trước khi tổ chức hành trình thực địa. Dùng GPS giả lập khi trình diễn. Điểm `poi-maintenance` dùng riêng để thử trạng thái INACTIVE.

## API công khai qua Gateway

Gửi JWT trong header `Authorization: Bearer <JWT>`. Gateway xác thực, ghi đè danh tính và chuyển tiếp. Tất cả đường dẫn dưới đây có tiền tố `/api/v1`. API trả envelope theo [hợp đồng v1](API_CONTRACT_V1.md).

| Phương thức và đường dẫn | Hành vi |
|---|---|
| GET /pois?q=Khuê | Tìm theo tên. Bỏ q để liệt kê cả điểm tạm đóng. |
| GET /pois/{id} | Chi tiết, trạng thái, tọa độ và bán kính. Chỉ người quản lý thấy ownerId và bản thảo bài đọc. |
| GET /pois/{id}/content | Kiểm tra contentId của người đang đăng nhập qua Progress. Khi chưa mở trả 403 CONTENT_LOCKED. Người quản lý có thể xem trước. |
| POST /pois | ORGANIZER hoặc ADMIN tạo điểm, nhận 201. Trùng mã trả 409. |
| PUT /pois/{id} | ADMIN hoặc ORGANIZER sở hữu điểm. Gửi đủ các trường và revision đã đọc. Bản cũ trả 409 STALE_REVISION. |
| GET /tours | Danh sách, tên và trạng thái tham gia của tài khoản. |
| GET /tours/{id} | Các nhiệm vụ theo thứ tự, trạng thái tham gia và danh sách mã nhiệm vụ đã hoàn thành. |
| POST /tours/{id}/join | TOURIST hoặc ADMIN tham gia. Gửi lại vẫn chỉ có một bản ghi cho cặp tour và tài khoản. |

Ví dụ tạo điểm bằng tài khoản ORGANIZER hoặc ADMIN

```json
{
  "poiId": "poi-demo",
  "name": "Điểm hẹn",
  "description": "Gặp hướng dẫn viên tại cổng.",
  "latitude": 21.0278,
  "longitude": 105.8355,
  "geofenceRadius": 50,
  "status": "ACTIVE"
}
```

Mã dùng 1–64 ký tự chữ và số ASCII, dấu gạch ngang hoặc gạch dưới. Tên tối đa 120 ký tự, giới thiệu tối đa 1.200 ký tự. Vĩ độ từ −90 đến 90, kinh độ từ −180 đến 180. Bán kính nguyên từ 1 đến 5.000 m. Dùng INACTIVE khi bảo trì để giữ liên kết lịch sử.

Điểm mới nằm trong danh mục. Muốn biến điểm thành một chặng cần cấu hình nhiệm vụ ở Tour, tổng số nhiệm vụ và quy tắc mở khóa ở Progress cùng contentId ở POI. Đối với chín chặng mẫu, ADMIN có thể sửa trường story tối đa 3.000 ký tự. Web dùng giọng đọc tiếng Việt của trình duyệt khi thiết bị hỗ trợ. Các mã mở khóa cũ được giữ nguyên để tương thích Progress. Nội dung cung cấp là bài đọc, không kèm tệp thu âm hay ảnh tư liệu.

## API nội bộ

- `GET /internal/v1/pois/{poiId}/geofence` chỉ trả sáu trường của hợp đồng v1. Điểm không tồn tại trả 404 NOT_FOUND. Điểm bảo trì trả 422 POI_INACTIVE.
- `GET /internal/v1/tours/{tourId}/quests/{questId}/verify?userId={userId}` xác minh nhiệm vụ, thành viên và tiến độ qua API Progress. Chưa tham gia trả 403 NOT_PARTICIPANT, sai thứ tự trả 422 QUEST_OUT_OF_ORDER, nhiệm vụ đã xong trả 409 QUEST_COMPLETED. Lỗi kết nối Progress trả 503 để có thể thử lại.
- Check-in lưu kết quả trước khi worker chuyển sự kiện cho Progress. Sau khi nhận 201, đợi dấu hoàn thành xuất hiện rồi đi tiếp. Nếu mất phản hồi, **Gửi lại** giữ nguyên khóa và nội dung yêu cầu.
- Các sự kiện Progress mới có thêm dữ liệu để đối chiếu POI, điểm và thời gian khi gửi lại. Bản ghi cũ chưa có các trường này chỉ đối chiếu checkInId, userId, tourId và questId.

## Nghiệm thu

```powershell
./scripts/test-poi.ps1 -Web
./scripts/test-tour.ps1 -Web
./scripts/test-journey.ps1
./scripts/test-reward-handoff.ps1 -Web
```

Hai lệnh đầu dùng container Python tạm để thử từ mạng nội bộ. Tài khoản usr-888 có sẵn chặng đầu nên lệnh Tour thử chặng thứ hai. Nếu đã đi tiếp, truyền UserId, QuestId và ExpectedPoiId tương ứng. Hai lệnh cuối tạo khách mới và ghi nhận thưởng thật trong cơ sở dữ liệu demo.

Để thử quản trị, chạy `./scripts/test-poi-management.ps1 -BaseUrl http://127.0.0.1:5180` bằng PowerShell 7 trên bản thử riêng. Lệnh tạo một điểm INACTIVE có mã ngẫu nhiên, thử quyền của ba vai trò, kiểm tra từ chối sửa chéo và xung đột phiên bản. Điểm thử còn trong cơ sở dữ liệu sau khi chạy.
