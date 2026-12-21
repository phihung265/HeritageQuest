# HeritageQuest · Buổi bảo vệ 10 phút

[Phiếu diễn tập chiều 24/12](docs/thi-24-12.md) có thứ tự slide, cách kiểm tra đúng môi trường và hướng dẫn mô phỏng GPS trên Chrome.

## 1. Chuẩn bị trước giờ học

Dùng bản Docker để giảng viên có thể kiểm tra **năm dịch vụ nghiệp vụ**. [Bản Internet](https://hanoi.heritagequest-vn.workers.dev) chạy Workers và D1 riêng. Tài khoản và tiến độ giữa hai bản độc lập.

Trên máy khác, lấy đúng commit của nhóm, mở PowerShell 7 ở thư mục gốc. Chuẩn bị Docker Desktop chạy Linux containers trên x86-64, Compose 2.24.4 trở lên, Node.js 22 và cổng 15183 trống. Tải image và build trước khi đến lớp. Chạy một lần khi có mạng.

```powershell
docker compose version
node --version
./scripts/test-course.ps1 -KeepRunning
```

Ghi lại tên `hq-course-xxxxxxxx-test` từ dòng `QA`. Chờ `PASS course acceptance`. Mở [web thử](http://127.0.0.1:15183) trong cửa sổ riêng tư. Các bài thử đã tạo thêm dữ liệu. Chọn đúng tuyến **Văn Miếu – Quốc Tử Giám** (`tour-101`) và người chơi mới. Nếu cần bộ dữ liệu sạch chỉ có ba tuyến mẫu, dùng [hướng dẫn chạy web](README.md) trên máy mới. Không xóa volume để làm sạch bản đang dùng.

## 2. Tài khoản và dữ liệu

- Dùng khách mới để trình diễn. Đăng ký từ phiên khách để giữ tiến độ. Mở trình duyệt thứ hai cho người tổ chức, đăng ký một tài khoản thử riêng và lấy mã người dùng trong hồ sơ.
- Chỉ trên **project QA vừa tạo**, nhập đúng tên và mã khi được hỏi. Đổi vai trò thu hồi phiên cũ. Đăng nhập lại. Nếu cần quản trị huy hiệu, thực hiện trên tài khoản QA thứ ba với `-Role ADMIN`. Không trình chiếu mật khẩu, JWT hay nội dung `.env`.

```powershell
$project = Read-Host 'Tên project QA vừa tạo'
if ($project -cnotmatch '^hq-course-[a-f0-9]{8}-test$') { throw 'Sai tên QA' }
$userId = Read-Host 'Mã tài khoản người tổ chức trên QA'
./scripts/set-auth-role.ps1 -Project $project -UserId $userId -Role ORGANIZER
```

## 3. Thứ tự trình diễn

| Phút | Người | Thao tác | Kiến thức cần giải thích |
|---|---|---|---|
| 0–2 | Kim Hải Long | Tìm “khue van cac”, xem ảnh, thử đọc bài khóa | POI giữ nội dung và hỏi Progress về quyền đọc |
| 2–4 | Nguyễn Quang Huy | Mở nháp, đổi thứ tự chặng, kiểm tra POI trước khi xuất bản | Tour gọi API của POI, đồng bộ định nghĩa với Progress |
| 4–6 | Hoàng Nguyễn Phi Hùng | Chọn tuyến Văn Miếu, tham gia, minh họa vị trí và kết quả gửi lại | Gateway xác thực, Check-in kiểm tra GPS và khóa chống trùng |
| 6–8 | Đào Danh Huy | Tải lại sau chặng đầu, chỉ ra tiến độ 1/4, bài đọc và lịch sử | Biên nhận, giao dịch cục bộ và đồng bộ qua HTTP |
| 8–10 | Hoàng Tùng Lâm | Đối chiếu 50 điểm, trình bày kết quả ngắt Reward và khôi phục | Gửi lại cùng mã check-in, chỉ cấp thưởng một lần |

## 4. Khi ngồi trong lớp

Ghim mô phỏng chỉ minh họa khoảng cách và thứ tự. Để có biên nhận ngay trong phiên đang trình chiếu, dùng [vị trí thử trên Chrome](docs/thi-24-12.md#thử-check-in-trong-lớp). Nếu Chrome không cấp quyền, chạy lệnh sau trên **đúng cổng QA**. Dữ liệu tọa độ do script cung cấp. Người chơi do script tạo khác phiên trình duyệt.

```powershell
node scripts/check-contracts.cjs
./scripts/test-journey.ps1 -BaseUrl http://127.0.0.1:15183
```

Kỳ vọng 9 chặng hợp lệ, 3 tuyến, tổng 180 + 140 + 90 = 410 điểm và 3 huy hiệu. Không dùng điểm của tour Postman 42 điểm để đối chiếu tuyến mẫu.

## 5. Bằng chứng kỹ thuật

Mở [kiến trúc](docs/architecture.md), [ERD](docs/data-model.md), [phân công và 10 câu phản biện](docs/defense.md) và [slide](docs/HeritageQuest.pptx). Giải thích vì sao có tám container thường trực và hai tác vụ khởi tạo. Chỉ ra năm thư mục có Dockerfile riêng, 38 thao tác OpenAPI và sáu tài khoản SQL ứng dụng tính cả Gateway.

Để diễn tập sự cố trước buổi học, dùng `./scripts/test-course.ps1 -Port 15184 -Recovery` với cổng trống. Lệnh tự tạo môi trường khác, chạy tuần tự và dừng môi trường đó khi kết thúc. Lưu kết quả trước buổi học vì lần gửi lại đầu tiên cần chờ một phút và lần tiếp theo phải đợi thêm năm phút.

## 6. Xử lý sự cố

| Dấu hiệu | Cách xử lý |
|---|---|
| GPS bị từ chối hoặc ngoài vùng | Dùng mô phỏng để giải thích, chuyển sang bằng chứng QA ở mục 4. Không nới bán kính. |
| Bản đồ nền không tải | Dùng danh sách địa điểm, ảnh cục bộ và sơ đồ thay thế. |
| 503 khi đăng nhập | Kiểm tra SQL và Gateway trong Docker Desktop. Chờ dịch vụ sẵn sàng rồi thử lại cùng tài khoản. |
| Đã nhận check-in nhưng chưa có điểm | Xem lịch sử và mã biên nhận, chờ đồng bộ. Không gửi chặng mới để bù điểm. |
| Cổng 15183 bận | Dùng `-Port 15185` khi khởi tạo, thay cổng tương ứng cho mọi lệnh gọi web. |

## 7. Dự phòng và kết thúc

Nếu mất Internet, giữ nguyên stack chạy sẵn và dùng localhost. Nếu Docker không chạy, dùng slide, log kiểm thử đã lưu và bản Internet khi có mạng. Nêu rõ phạm vi từng bằng chứng. Trước khi rời lớp, đóng phiên khách, dừng đúng project QA trong Docker Desktop, giữ volume. Khi cần khôi phục dữ liệu làm theo [quy trình sao lưu SQL](scripts/database.ps1) trên bản sao riêng.
