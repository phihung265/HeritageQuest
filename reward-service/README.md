# Reward Service

Phần của Hoàng Tùng Lâm trong dự án HeritageQuest. Service ghi điểm khi người chơi hoàn thành nhiệm vụ, cấp huy hiệu và tính bảng xếp hạng theo tour. Admin có thể tạo, sửa hoặc tắt huy hiệu.

## Chạy riêng trên máy

Cần Java 25. Mở thư mục `reward-service` trong VS Code rồi chạy trong PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

Khi service chạy, mở [API Ping](http://localhost:8085/api/v1/rewards/ping) để kiểm tra hoặc mở [Swagger UI](http://localhost:8085/swagger-ui.html) để xem API. Dữ liệu chạy riêng được lưu bằng H2 trong thư mục `data`.

Chạy bộ test bằng `.\mvnw.cmd test`. Các bài test dùng H2 trong bộ nhớ.

## Thử bằng Postman

Import [collection của Reward Service](postman/Reward-Service.postman_collection.json) và để `baseUrl` là `http://localhost:8085`. Bấm Send theo thứ tự dưới đây. Bước 2 tạo dữ liệu mới cho các bước tiếp theo.

| Bước | Request | Kết quả cần thấy |
| --- | --- | --- |
| 1 | Ping | `200`, service đang chạy |
| 2 | Grant first reward | `201`, cộng 50 điểm |
| 3 | Replay same reward | `200`, mã giao dịch giống bước 2 |
| 4 | Reject duplicate check-in with a new key | `409`, lượt check-in đã được thưởng |
| 5 | My rewards | Tổng vẫn là 50 điểm, có huy hiệu First Discovery |
| 6 | Tour leaderboard | Người chơi vừa test có 50 điểm trong tour |
| 7 | Admin badge catalog | Xem được danh mục huy hiệu |

## API

| Phương thức và đường dẫn | Dùng để |
| --- | --- |
| `GET /api/v1/rewards/ping` | Kiểm tra service |
| `GET /api/v1/rewards/me` | Xem điểm và huy hiệu của mình |
| `GET /api/v1/rewards/tours/{tourId}/leaderboard` | Xem bảng xếp hạng của tour. Tham số `limit` mặc định là 20 và nhận từ 1 đến 100. |
| `GET /api/v1/rewards/admin/badges` | Xem danh mục huy hiệu |
| `POST /api/v1/rewards/admin/badges` | Tạo huy hiệu |
| `PUT /api/v1/rewards/admin/badges/{code}` | Sửa huy hiệu hoặc tắt cấp mới bằng `active: false` |
| `POST /internal/v1/rewards/grant` | Nhận yêu cầu trao thưởng từ Progress |

Khi chạy qua Gateway, Gateway gắn `X-User-Id` và `X-User-Role`. Nhóm API quản lý huy hiệu yêu cầu vai trò `ADMIN`.

## Cộng điểm và cấp huy hiệu

Mỗi người được tính điểm một lần cho mỗi nhiệm vụ trong một tour. Điểm do Progress gửi sang. Huy hiệu được xét riêng và mỗi loại chỉ cấp một lần cho mỗi người trên toàn hệ thống.

- **First Discovery** khi hoàn thành nhiệm vụ đầu tiên.
- **Heritage Explorer** khi hoàn thành đủ ba nhiệm vụ.
- **Master Explorer** khi hoàn thành một tour.

Bảng xếp hạng tính tổng điểm trong từng tour. Người bằng điểm được xếp cùng hạng và hiển thị theo thứ tự mã người dùng.

## Ghép với Progress

Progress gọi `POST /internal/v1/rewards/grant` và gửi `Idempotency-Key` dạng UUID v4. Khi gửi lại, giữ nguyên khóa và nội dung. Đây là mẫu dữ liệu cho nhóm đối chiếu khi ghép.

```json
{
  "checkInId": "chk-9999",
  "userId": "usr-888",
  "tourId": "tour-101",
  "questId": "quest-201",
  "earnedPoints": 50,
  "isTourCompleted": false
}
```

Lần đầu Reward trả `201`. Gửi lại đúng yêu cầu trả `200` với cùng mã giao dịch, số điểm và danh sách mã huy hiệu đã cấp. Đổi nội dung nhưng dùng lại khóa cũ, hoặc dùng khóa mới để xin thưởng cho lượt check-in hay nhiệm vụ đã được thưởng, sẽ nhận `409`. Progress có thể gửi 0 điểm nếu nhiệm vụ chỉ cần được ghi nhận để xét huy hiệu.

## Chạy cùng dự án

Chạy từ thư mục gốc HeritageQuest.

```powershell
.\scripts\setup.ps1
docker compose up -d --build
docker compose ps -a
```

Bản Docker lưu dữ liệu trong `HQ_Reward` trên SQL Server. Dữ liệu H2 khi chạy riêng nằm trong file trên máy. Trong mạng Docker, Gateway và Progress dùng địa chỉ `http://reward-service:8085`. Nếu `.env` cũ có `REWARD_URL` trỏ tới service giả lập, xóa dòng đó để Compose dùng địa chỉ mặc định.

Tạo token demo rồi dùng token để kết nối ở [giao diện HeritageQuest](http://localhost:5173).

```powershell
.\scripts\token.ps1 -UserId tourist-reward -Role TOURIST
.\scripts\token.ps1 -UserId admin-reward -Role ADMIN
```

- **Tourist** xem Thành tích và Bảng xếp hạng. Nếu gọi API quản lý huy hiệu thì nhận `403`.
- **Admin** vào Quản lý huy hiệu, thử tạo, sửa, tắt một huy hiệu rồi tải lại trang để kiểm tra dữ liệu đã lưu.

Docker Compose mặc định vẫn dùng Progress giả lập. Có thể dùng Postman để kiểm tra riêng việc cộng điểm. Khi ghép Progress thật, thử một lượt check-in và gửi lại yêu cầu trao thưởng để kiểm tra điểm chỉ tăng một lần.
