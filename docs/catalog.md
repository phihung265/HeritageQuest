# POI Content và Tour & Quest

Chạy `./scripts/deploy-web.ps1` tại thư mục gốc và mở [HeritageQuest](http://localhost:5180). Hai container cùng build từ [catalog](../catalog). Spring chỉ nạp controller của profile được chọn. Mỗi container nhận đúng mật khẩu của mình. Hai service không truy vấn cơ sở dữ liệu của nhau.

| Profile | Docker DNS | Cơ sở dữ liệu | Quyền SQL |
|---|---|---|---|
| poi | http://poi:8081 | HQ_POIContent | hq_poi đọc, ghi Pois, POIContents và POIImages |
| tour | http://tour:8082 | HQ_TourQuest | hq_tour đọc, ghi Tours và Quests, thêm và đọc TourParticipants |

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

Bốn tâm vùng 50 m của tour-101 tham khảo [© OpenStreetMap contributors, ODbL](https://www.openstreetmap.org/copyright). Đây là các điểm trên bản đồ, chưa đo GPS tại chỗ. Năm điểm khác dùng tọa độ mẫu. Dùng GPS giả lập khi trình diễn. Điểm poi-maintenance dành cho thử INACTIVE.

| Điểm | Vĩ độ | Kinh độ |
|---|---:|---:|
| [Khuê Văn Các](https://www.openstreetmap.org/way/702185155) | 21.0285866 | 105.8358909 |
| [Khu nhà bia phía đông](https://www.openstreetmap.org/way/702185156) | 21.0287027 | 105.8361855 |
| [Văn Miếu Môn](https://www.openstreetmap.org/way/702185143) | 21.0276318 | 105.8355102 |
| [Khu Thái Học](https://www.openstreetmap.org/node/6597968743) | 21.0296363 | 105.8361363 |

Ví dụ tọa độ trong hợp đồng v1 thuộc dữ liệu cũ. Khi thử bằng mã, lấy tâm từ GET /pois/{id}. Khởi tạo lại chỉ cập nhật tâm cũ của điểm mẫu chưa biên tập. [Nguồn và giấy phép của bảy ảnh](../web/images/credits.html) đi kèm ứng dụng.

## Xem trước trên trang chủ

`GET /api/v1/explore` cho phép xem danh mục trước khi đăng nhập. Gateway gọi song song
`/internal/v1/explore/places` của POI và `/internal/v1/explore/tours` của Tour. Trong `data` có ba trường.

- `places` chỉ gồm điểm đang hoạt động và chưa ẩn. Mỗi điểm có `poiId`, `name`, `description`, `latitude`, `longitude` và `imageUrl`. Bài đọc sau check-in và thông tin chủ sở hữu không xuất hiện.
- `tours` gồm các tuyến đã xuất bản có đủ điểm công khai. Mỗi tuyến có `tourId`, `name` và `stops` là danh sách mã điểm theo thứ tự chặng.
- `toursAvailable` bằng `false` nếu Tour không phản hồi. Khi đó danh sách tuyến trống, người xem vẫn duyệt được các điểm trên bản đồ.

Trang tự cập nhật sau mỗi 30 giây khi đang hiển thị và khi quay lại cửa sổ. Nếu không tải được danh mục, trang báo lỗi và giữ lần tải thành công gần nhất cho đến khi tải lại được.

Chạy `node scripts/test-explore.cjs hq-example-test` với tên dự án Compose thử nghiệm có dữ liệu mẫu, Chrome và Playwright. Kịch bản tạo điểm, xuất bản tour, ẩn điểm và tạo phiên khách. Chỉ chạy trên cơ sở dữ liệu thử nghiệm riêng.

## API qua Gateway yêu cầu đăng nhập

Gửi JWT trong header `Authorization: Bearer <JWT>`. Gateway xác thực, ghi đè danh tính và chuyển tiếp. Tất cả đường dẫn dưới đây có tiền tố `/api/v1`. API trả envelope theo [hợp đồng v1](API_CONTRACT_V1.md).

| Phương thức và đường dẫn | Hành vi |
|---|---|
| GET /pois?q=Khuê | Tìm theo tên. Bỏ q để liệt kê cả điểm tạm đóng. |
| GET /pois/{id} | Chi tiết, trạng thái, tọa độ và bán kính. Chỉ người quản lý thấy ownerId và bản thảo bài đọc. |
| GET /pois/{id}/content | Kiểm tra contentId của người đang đăng nhập qua Progress. Khi chưa mở trả 403 CONTENT_LOCKED. Người quản lý có thể xem trước. |
| POST /pois | ORGANIZER hoặc ADMIN tạo điểm, nhận 201. Trùng mã trả 409. |
| PUT /pois/{id} | ADMIN hoặc ORGANIZER sở hữu điểm. Gửi đủ các trường và revision đã đọc. Bản cũ trả 409 STALE_REVISION. |
| DELETE /pois/{id}?revision=n | Ẩn điểm. Để hiện lại, PUT với hidden=false và revision mới. |
| GET /tours/admin | ADMIN thấy mọi bản nháp và tour công khai. ORGANIZER thấy các tour mình sở hữu. |
| POST /tours/admin | Tạo nháp với name và quests, trả 201. |
| PUT /tours/admin/{id} | Gửi name, revision và toàn bộ quests theo thứ tự mong muốn. |
| DELETE /tours/admin/{id}?revision=n | Lưu trữ bản nháp, loại khỏi danh sách. |
| POST /tours/admin/{id}/publish?revision=n | Kiểm tra điểm, đồng bộ Progress rồi khóa tour đã xuất bản. |
| GET /tours | Danh sách, tên và trạng thái tham gia của tài khoản. |
| GET /tours/mine | Tour đã xuất bản mà tài khoản hiện tại đã tham gia, mới nhất trước. |
| GET /tours/{id}/quests | Nhiệm vụ đang bật của tour đã xuất bản theo thứ tự. |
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

Trường story nhận tối đa 3.000 ký tự. Trường imageUrl nhận URL HTTPS hoặc đường dẫn ảnh có sẵn như /images/poi-001.jpg. Gửi chuỗi rỗng để gỡ ảnh. Web dùng giọng đọc tiếng Việt của thiết bị nếu có. Hãy nhập bài đọc trước khi xuất bản tour vì Progress chốt danh sách mã nội dung tại thời điểm xuất bản. Sửa lời bài đọc giữ nguyên mã cũ.

Ví dụ lưu bản nháp gồm hai nhiệm vụ

```json
{
  "name": "Khám phá Văn Miếu",
  "quests": [
    {"poiId":"poi-003","expectedPoints":20},
    {"poiId":"poi-001","expectedPoints":30}
  ]
}
```

Mảng quests theo thứ tự có tối đa 30 chặng khác POI, mỗi chặng 0–10.000 điểm. Có thể lưu nháp rỗng. Khi xuất bản cần ít nhất một chặng. Sau khi xuất bản, tạo bản sao để sửa lịch trình mà vẫn giữ nguyên tiến độ cũ. Chi tiết tour trả thêm progressPercent và status.

## API nội bộ

- `PUT /internal/v1/progress/tours/{tourId}/definition` nhận `revision` dương và 1–30 `stages` gồm `questId` và `contentId` tùy chọn. Progress trả lại mã tour, phiên bản và số chặng.
- `GET /internal/v1/tours/{tourId}/participants/{userId}` trả trạng thái tham gia và thời điểm tham gia. `GET /internal/v1/tours/{tourId}/quest-count` trả tổng nhiệm vụ đang bật. Các API nội bộ chỉ dùng trong mạng dịch vụ.

- `GET /internal/v1/pois/{poiId}/geofence` chỉ trả sáu trường của hợp đồng v1. Điểm không tồn tại trả 404 NOT_FOUND. Điểm bảo trì trả 422 POI_INACTIVE.
- `GET /internal/v1/tours/{tourId}/quests/{questId}/verify?userId={userId}` xác minh nhiệm vụ, thành viên và tiến độ qua API Progress. Chưa tham gia trả 403 NOT_PARTICIPANT, sai thứ tự trả 422 QUEST_OUT_OF_ORDER, nhiệm vụ đã xong trả 409 QUEST_COMPLETED. Lỗi kết nối Progress trả 503 để có thể thử lại.
- Check-in lưu kết quả trước khi worker chuyển sự kiện cho Progress. Sau khi nhận 201, đợi dấu hoàn thành xuất hiện rồi đi tiếp. Nếu mất phản hồi, **Gửi lại** giữ nguyên khóa và nội dung yêu cầu.
- Các sự kiện Progress mới có thêm dữ liệu để đối chiếu POI, điểm và thời gian khi gửi lại. Bản ghi cũ chưa có các trường này chỉ đối chiếu checkInId, userId, tourId và questId.

## Xuất bản và phục hồi

Khi mở chi tiết tour đã tham gia hoặc kiểm tra quyền đọc nội dung, Catalog chờ Progress tối đa 1,5 giây mỗi lượt và thử lại một lần sau 200 ms nếu gặp lỗi kết nối hoặc lỗi HTTP tạm thời. Riêng xác minh nội bộ chỉ gọi một lần, chờ tối đa 2,6 giây để còn thời gian xử lý trong giới hạn 3 giây của Check-in. Chỉ phản hồi 404 `NOT_FOUND` đúng hợp đồng của Progress mới được hiểu là người dùng chưa có tiến độ.

Nếu mất phản hồi khi xuất bản, giao diện đọc lại danh sách quản trị và kiểm tra mã tour, trạng thái `PUBLISHED` cùng phiên bản kế tiếp trước khi báo thành công. Trình duyệt không tự gửi lại lệnh xuất bản.

Tour kiểm tra POI rồi gửi định nghĩa sang Progress. Mỗi lần gọi có tối đa 4 giây. Khi gặp lỗi kết nối, hết thời gian chờ hoặc HTTP 408, 500, 502, 503, 504, Tour đợi 200 ms và thử lại một lần tại bước bị lỗi. Hai bước có tổng thời gian chờ tối đa 10 giây trong giới hạn 12 giây của Gateway. Log Tour ghi mã tour, phiên bản, dịch vụ, lượt gọi, thời gian và nguyên nhân.

Progress khóa bản ghi hoặc khoảng khóa của tour trong giao dịch SQL Server. Gọi lại cùng phiên bản, số chặng và quy tắc giữ nguyên dữ liệu. Phiên bản cũ hoặc cùng phiên bản nhưng khác quy tắc trả 409. Tour kiểm tra xác nhận từ Progress trước khi công khai. Phản hồi sai trả 502. Khi hết lượt, 503 `PUBLICATION_PENDING` giữ nguyên bản nháp để xuất bản lại sau khi dịch vụ hồi phục. Chạy `progress-init` để bổ sung cột nullable `definition_revision` trước khi nâng cấp Progress và Tour cùng đợt.

## Đối chiếu với bản Tour độc lập

Progress giữ API `PUT /internal/v1/progress/tours/{tourId}/quest-count` cho tour chưa có phiên bản. Với tour đã nhận `definition`, gửi lại đúng số chặng chỉ trả kết quả hiện có. Gửi số khác trả 409 `VERSIONED_DEFINITION` và giữ nguyên tiến độ cùng quy tắc mở khóa.

Bản [tour](../tour) dùng JPA, database `heritage_tour` và đường dẫn `/api/v1/admin/tours`. Bản riêng có API quản lý từng nhiệm vụ, liên kết POI, gỡ xuất bản và lưu trữ. Các thao tác ghi yêu cầu `Idempotency-Key`. Bản tích hợp quản lý toàn bộ bản nháp theo phiên bản ở `/api/v1/tours/admin`, khóa thứ tự khi công khai và kiểm tra tiến độ trước khi check-in. Các danh sách của bản tích hợp dùng `tourId`, `questId` và `expectedPoints` theo hợp đồng của web hiện tại. Giữ riêng cấu hình cho hai database. Không trỏ Gateway vào bản độc lập hoặc gửi số nhiệm vụ thử vào Progress dùng chung.

## Nghiệm thu

```powershell
./scripts/test-poi.ps1 -Web
./scripts/test-tour.ps1 -Web
./scripts/test-journey.ps1
./scripts/test-reward-handoff.ps1 -Web
```

Hai lệnh đầu dùng container Python tạm để thử từ mạng nội bộ. Tài khoản usr-888 có sẵn chặng đầu nên lệnh Tour thử chặng thứ hai. Nếu đã đi tiếp, truyền UserId, QuestId và ExpectedPoiId tương ứng. Hai lệnh cuối tạo khách mới và ghi nhận thưởng thật trong cơ sở dữ liệu demo.

Để thử quản trị, chạy `./scripts/test-poi-management.ps1 -BaseUrl http://127.0.0.1:5180` bằng PowerShell 7 trên bản thử riêng. Lệnh tạo một điểm INACTIVE có mã ngẫu nhiên, thử quyền của ba vai trò, kiểm tra từ chối sửa chéo và xung đột phiên bản. Điểm thử còn trong cơ sở dữ liệu sau khi chạy.
