# Bảo vệ HeritageQuest trong 10 phút

Dùng Docker Java và SQL Server để chứng minh kiến trúc. Mở [slide](HeritageQuest.pptx), [sơ đồ](architecture.md) và [bản thử](http://127.0.0.1:15183) trước buổi báo cáo. Chuẩn bị riêng dữ liệu thử theo [hướng dẫn nghiệm thu](acceptance.md). Không trình chiếu tệp .env, chuỗi kết nối, JWT, cookie hoặc mật khẩu.

## Phân vai và bằng chứng

| Thời gian | Thành viên | Màn trình diễn | Bằng chứng |
|---|---|---|---|
| 0–2 phút | Kim Hải Long | Giới thiệu Văn Miếu. Mở POI và thử đọc bài khi chưa check-in. | [POI](../poi), [8 thao tác API](openapi/poi.json), 403 khi bài còn khóa |
| 2–4 phút | Nguyễn Quang Huy | Tạo nháp, sắp thứ tự chặng. Ẩn POI, thử xuất bản, sau đó mở lại POI và xuất bản cùng bản nháp. | [Tour](../tour), [14 thao tác](openapi/tour.json), 422 khi điểm không hợp lệ |
| 4–6 phút | Hoàng Nguyễn Phi Hùng | Chỉ ra Gateway tích hợp Auth. Thử GPS ngoài vùng rồi xác minh yêu cầu đúng hai lần với cùng khóa. | [Check-in](../checkin), [1 thao tác](openapi/checkin.json), cùng mã biên nhận |
| 6–8 phút | Đào Danh Huy | Tải lại trang sau chặng đầu của tour-101. Mở tiến độ, lịch sử và bài đọc. | [Progress](../progress), [8 thao tác](openapi/progress.json), 1/4 chặng tương ứng 25% |
| 8–10 phút | Hoàng Tùng Lâm | Mở giao dịch thưởng, điểm và huy hiệu. Dùng kết quả thử ngắt Reward để giải thích cách gửi lại. | [Reward](../reward-service), [7 thao tác](openapi/reward-service.json), 50 điểm sau chặng đầu, 410 điểm và 3 huy hiệu khi đi đủ ba tuyến |

**Hai bộ dữ liệu khác nhau.** Tour-101 có 4 chặng và 180 điểm. Collection Postman tạo một tour thử một chặng, 42 điểm. Mỗi lượt thử dùng người chơi mới. Không cộng các kết quả đó vào nhau.

## Kiểm chứng ngay tại lớp

Từ thư mục gốc với PowerShell 7, dùng đúng project thử do [hướng dẫn demo](../DEMO_GUIDE.md) tạo. Sao chép tên ở dòng `QA` của `test-course.ps1 -KeepRunning`. Cấu hình dưới đây dùng cổng mặc định 15183. Nếu chạy với `-Port`, thay giá trị đó ở biến `HQ_WEB_PORT`. Bản dựng thủ công trong [hướng dẫn nghiệm thu](acceptance.md) có tên khác.

```powershell
$project = Read-Host 'Tên project QA vừa tạo'
if ($project -cnotmatch '^hq-course-[a-f0-9]{8}-test$') { throw 'Sai tên QA' }
$qa = @('compose','-p',$project,'-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','-f','compose.local-login.yaml','-f','compose.docs.yaml')
$env:HQ_WEB_PORT='15183'
$address = docker @qa port web 80
if ($LASTEXITCODE -or $address -cne "127.0.0.1:$env:HQ_WEB_PORT") { throw 'Kiểm tra lại tên và cổng QA' }
docker @qa ps --format '{{.Service}} {{.Image}} {{.Status}}'
node scripts/check-contracts.cjs
if ($LASTEXITCODE) { throw 'Kiểm tra lại hợp đồng API' }
./scripts/test-journey.ps1 -BaseUrl "http://$address"
```

Mở tab Network của trình duyệt hoặc [collection Postman](../postman/HeritageQuest-Integrated.postman_collection.json). Chỉ hiển thị phương thức, đường dẫn, HTTP status và kết quả nghiệp vụ. Để diễn lại GPS trong lớp, dùng bài thử Playwright ở [mục kiểm thử giao diện](acceptance.md). Ghim giả lập trong bản đồ chỉ minh họa khoảng cách.

## Cập nhật một dịch vụ

Đảm bảo project QA chạy ổn định. Thay `tour` bằng một trong `poi`, `checkin`, `progress` hoặc `reward-service` để kiểm tra thành viên khác. Mỗi thư mục tự build từ Dockerfile riêng. Cấu hình đầy đủ do các tệp Compose ở gốc cung cấp.

```powershell
$other = docker @qa ps -q poi
docker @qa build tour
if ($LASTEXITCODE) { throw 'Build thất bại' }
docker @qa up -d --no-deps --no-build tour
if ($LASTEXITCODE -or $other -ne (docker @qa ps -q poi)) { throw 'Kiểm tra lại container' }
```

Chờ Tour sẵn sàng. Kiểm tra lại danh sách tour và chi tiết từ Gateway. Các lệnh dưới đây sẽ tạm dừng dịch vụ trong project thử. Chỉ diễn tập trước buổi thi, trong cùng cửa sổ PowerShell đã kiểm tra `$project`. Chạy tuần tự, mỗi bài đợi bài trước kết thúc.

```powershell
./scripts/test-independence.ps1 -Project $project
./scripts/test-auth-recovery.ps1 -Project $project
./scripts/test-reward-handoff.ps1 -Project $project -Web -Recovery
```

Bài đầu kiểm tra năm image riêng và 36 cặp tài khoản–database, gồm sáu trường hợp cho phép. Mỗi khi dừng một dịch vụ, Gateway báo 502 hoặc 503 với mã tương ứng. Bốn đường dẫn còn lại phải giữ kết quả. Phép thử GET vào Check-in cần nhận 405 vì API chỉ cho POST. Bộ `test-journey` xác nhận POST thực tế. Khi dịch vụ chạy lại, bài thử đối chiếu ID container và kiểm tra cả năm đường dẫn. Bài này không khẳng định mọi nghiệp vụ vẫn chạy khi thiếu dịch vụ phụ thuộc.

## Phản biện theo thành viên

### Kim Hải Long · POI Content

**Tại sao không gửi luôn bài đọc cho trình duyệt rồi ẩn bằng CSS?** Người dùng có thể đọc phản hồi HTTP. POI loại nội dung khỏi danh sách công khai, kiểm tra quyền qua Progress trước khi trả bài và từ chối điểm ẩn. Chủ sở hữu có quyền quản trị riêng.

**Nếu Progress mất kết nối thì sao?** POI có thể trả danh sách điểm. Với bài đang khóa, POI không cấp quyền nếu chưa xác minh được. Lỗi kết nối tạm thời có giới hạn thử lại.

### Nguyễn Quang Huy · Tour & Quest

**Tour có truy vấn bảng POI không?** Tour lưu mã điểm. Khi xuất bản, Tour gọi POI và cung cấp định nghĩa chặng cho Progress. Không có quyền đọc trực tiếp database POI.

**Hai người cùng sửa thì sao?** Lệnh sửa phải khớp phiên bản hiện hành. Bản cũ nhận 409. Tour đã xuất bản giữ thứ tự cho người đang tham gia. Người tổ chức có thể tạo bản nháp mới.

### Hoàng Nguyễn Phi Hùng · Check-in và Gateway

**Vì sao Docker có tám container thường trực?** Năm container nghiệp vụ, một Gateway tích hợp Auth, một web server và một SQL Server. Hai tác vụ khởi tạo kết thúc sau khi chuẩn bị schema. Mỗi dịch vụ nghiệp vụ có API và image riêng.

**Mất mạng sau khi gửi có cộng hai lần không?** Trình duyệt giữ khóa và nội dung cũ. Check-in trả biên nhận đã lưu, đổi dữ liệu với cùng khóa trả 409. Một mẫu GPS hợp lệ chỉ chứng minh dữ liệu vượt qua quy tắc xác minh.

### Đào Danh Huy · Progress

**Vì sao 201 rồi mà chưa có ngay điểm?** Check-in ghi biên nhận và việc cần chuyển trong giao dịch cục bộ. Progress tiêu thụ sự kiện, ghi tiến độ và yêu cầu thưởng. Đồng bộ có độ trễ. Đối chiếu lịch sử theo mã check-in.

**Khi dịch vụ lỗi kéo dài thì làm gì?** Kiểm tra trạng thái gửi, số lần thử và hàng chờ. Khi hết lượt, xử lý theo [quy trình đối soát](../README.md), giữ mã check-in ban đầu.

### Hoàng Tùng Lâm · Reward

**Reward xử lý bản gửi lại ra sao?** Đối chiếu mã check-in và dữ liệu giao dịch. Thử gửi lại cùng biên nhận và kiểm tra tổng điểm vẫn là 50. Dữ liệu mâu thuẫn cần đối soát.

**Bảng xếp hạng dùng tổng điểm nào?** Điểm hồ sơ cộng dồn qua các tour. Xếp hạng lọc giao dịch của tour đang xem. Với ba tour mẫu, 180 + 140 + 90 = 410.

## Giới hạn cần nói rõ

Cả năm dịch vụ dùng chung máy chủ SQL nên có thể cùng bị ảnh hưởng khi SQL dừng. Website Workers dùng D1 độc lập. [Đánh giá hạ tầng](hosting.md) ghi rõ điều kiện công khai bản Java. Chưa có kết quả đo GPS thực địa hoặc kiểm thử tải lớn.
