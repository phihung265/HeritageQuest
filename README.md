# HeritageQuest · Nhóm 4

Bản tích hợp gồm React, Gateway, POI Content, Tour & Quest, Check-in, Progress, Reward và SQL Server 2022. Mỗi dịch vụ nghiệp vụ dùng một tài khoản và cơ sở dữ liệu riêng. POI và Tour build từ cùng mã nguồn [catalog](catalog) và chạy ở hai container với profile riêng.

Thư mục [tour](tour) là bản thực hành độc lập, dùng database `heritage_tour` và giao diện thử riêng. Bản tích hợp dùng `HQ_TourQuest`, xác thực JWT tại Gateway và đồng bộ phiên bản với Progress. Xem [khác biệt API](docs/catalog.md) trước khi cấu hình dịch vụ.

## Hồ sơ môn học

- [Tổng quan, SRS, quy trình, ca sử dụng và hoạt động](docs/requirements.md)
- [Kiến trúc SOA, thành phần, trình tự và triển khai](docs/architecture.md) cùng [ERD từng dịch vụ](docs/data-model.md)
- [Hướng dẫn thao tác và API](docs/guide.md), [POI và Tour](docs/catalog.md), [hợp đồng v1](docs/API_CONTRACT_V1.md)
- [Đối chiếu phân công, kế hoạch và ca kiểm thử](docs/acceptance.md)
- [Slide báo cáo nhóm](docs/HeritageQuest.pptx) và [kịch bản trình diễn](docs/demo.md)

## Môi trường web chung của nhóm

Từ thư mục repo trên máy có Docker Compose 2.24.4 trở lên và PowerShell, chạy:

```powershell
./scripts/deploy-web.ps1
```

Mở [HeritageQuest](http://localhost:5180) và bấm **Vào trải nghiệm**. Mỗi lần bấm, Gateway cấp một phiên khách TOURIST riêng có hiệu lực một giờ. Để dùng lại một mã người dùng cụ thể, chọn **Đăng nhập**, nhập token từ lệnh dưới đây vào ô **Mã truy cập (JWT)** rồi bấm **Kết nối**. Khi deploy lên tên miền, web dùng chế độ nhập JWT. Bản web dùng POI và Tour trên SQL Server. Nếu chuyển từ bản cũ, bỏ các dòng `POI_URL=http://fixtures:8080` và `TOUR_URL=http://fixtures:8080` trong `.env` để dùng cấu hình mặc định.

Chọn một tour, bấm **Tham gia hành trình**, chọn **Trong vùng** rồi **Check-in**. Khi tiến độ đồng bộ, trang mở bài đọc. Bấm **Đến chặng tiếp theo** để đi tiếp. Mỗi lượt trải nghiệm mới có tài khoản riêng. Để xem lại tiến độ sau khi tải lại trang, dùng JWT với cùng UserId. Tài khoản mẫu `usr-888` đã hoàn thành chặng đầu Văn Miếu từ dữ liệu khởi tạo.

| Hành trình | Nhiệm vụ | Tổng điểm |
|---|---|---:|
| Văn Miếu – Quốc Tử Giám | quest-201 đến quest-204 | 180 |
| Hoàng thành Thăng Long | quest-211 đến quest-213 | 140 |
| Chùa Một Cột | quest-221 và quest-222 | 90 |

Để quản lý các điểm có sẵn, tạo JWT bằng `./scripts/token.ps1 -UserId curator-demo -Role ADMIN`, đăng nhập và chọn **Quản lý điểm**. Vai trò ORGANIZER được tạo điểm và sửa điểm mình sở hữu. [Hướng dẫn POI và Tour](docs/catalog.md) mô tả từng API, kiểm tra quyền, điều kiện mở khóa và giới hạn dữ liệu GPS.

```powershell
./scripts/token.ps1 -UserId ('tourist-' + [guid]::NewGuid())
```

Script tạo secret cho lần chạy đầu, build phiên bản trong checkout hiện tại và chờ các API sẵn sàng. Chạy lại cùng lệnh sau khi cập nhật mã. Project Compose `heritagequest-web` có volume SQL riêng. Giữ file `.env` trên máy deploy cùng với volume của project. Cổng web local có thể đổi bằng `HQ_WEB_PORT` trong `.env`.

**Để cả nhóm truy cập qua HTTPS**, chạy cùng lệnh trên máy chủ Docker của nhóm. Trỏ DNS của tên miền tới máy chủ, cho phép kết nối TCP đến cổng 80 và 443, rồi thêm `HQ_DOMAIN=ten-mien-cua-nhom` vào `.env` (dùng tên miền đầy đủ). Script bật Caddy để cấp và gia hạn chứng chỉ, cấu hình origin cho Gateway và kiểm tra web tại địa chỉ HTTPS. Dữ liệu chứng chỉ được lưu trong volume của Caddy.

Xem trạng thái và log từ thư mục repo:

```powershell
$stack = @('compose','-p','heritagequest-web','-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','--profile','https')
docker @stack ps -a
docker @stack logs --tail 80 web gateway poi tour checkin progress reward-service
```

Chạy `./scripts/test-journey.ps1` để thử cả 9 nhiệm vụ trên cổng 5180. Khi đổi cổng, thêm `-BaseUrl http://127.0.0.1:PORT`. Kịch bản tạo khách mới, kiểm tra thứ tự, chống cộng trùng, 12 lượt mở khóa, 410 điểm và huy hiệu. Các tài khoản kiểm thử có thể xuất hiện trong bảng xếp hạng demo.

Để thử riêng Reward, chạy `./scripts/test-reward-handoff.ps1 -Web`. Script tạo một khách thử, gửi cùng check-in hai lần qua cổng web và kiểm tra tài khoản nhận đúng 50 điểm.

## Bản kiểm tra lỗi với Tour và Progress giả lập

Để thử GPS trên điện thoại ngay, mở [bản mô phỏng HeritageQuest trên Sites](https://heritagequest-gps-nhom4.hiro-hazakur-5097.chatgpt.site). Chọn **Trong vùng** hoặc **Ngoài vùng** rồi bấm **Check-in**. Kết quả được tính trong trình duyệt. Các bước dưới đây chạy bản tích hợp có Gateway, SQL Server và Check-in Service.

Cần Docker Desktop chạy Linux containers, PowerShell và mạng để tải image, dependency và lớp bản đồ OpenStreetMap. Từ thư mục dự án:

```powershell
./scripts/setup.ps1
docker compose up -d --build
docker compose ps -a
./scripts/token.ps1 -UserId ('tourist-'+[guid]::NewGuid())
```

Chạy setup một lần để tạo .env. Chờ SQL healthy, db-init thoát 0 và log Gateway báo Started. Mở [màn hình check-in](http://localhost:5173) và dán JWT. Gateway nghe tại http://localhost:8080. Token HS256 có hiệu lực một giờ, issuer heritagequest, audience heritagequest-api. Script cấp token dành cho người vận hành demo. Giao diện giữ token trong bộ nhớ của tab. Khi đổi WEB_PORT, đặt UI_ORIGIN trùng origin mới.

## Chạy đủ năm dịch vụ trên cổng 5173 và 8080

Chạy lại `./scripts/setup.ps1` để bổ sung mật khẩu Progress và Reward còn thiếu trong `.env`. Từ thư mục repo, chạy:

```powershell
docker compose -f compose.yaml -f compose.progress.yaml up -d --build
```

Khi các service đã khởi động, chạy `./scripts/test-progress.ps1` để gửi lại cùng một check-in qua Gateway và kiểm tra Progress ghi nhận một nhiệm vụ hoàn thành với 50 điểm.

Cấu hình này thay Tour giả lập bằng Tour tại `http://tour:8082`, nối Check-in và Gateway với Progress tại `http://progress:8083`. Job `progress-init` tạo schema, dữ liệu mẫu và tài khoản ứng dụng trên SQL Server của stack. Dùng JWT của cùng người dùng để gọi `GET /api/v1/progress/tours/tour-101` qua Gateway sau khi check-in. Progress gửi yêu cầu trao thưởng tới `http://reward-service:8085` mặc định. Xem điểm và huy hiệu qua Gateway ở `GET /api/v1/rewards/me`. Các bài thử phục hồi dùng fixture bên dưới chạy với `compose.yaml` mặc định.

Chạy `./scripts/test-reward-handoff.ps1` để kiểm tra cùng một check-in gửi hai lần chỉ cấp 50 điểm. Trên stack demo, chạy thêm `./scripts/test-reward-handoff.ps1 -Recovery` để tạm dừng Reward, gửi check-in, khởi động lại Reward và chờ Progress tự gửi lại. Scheduler quét mỗi 5 phút.

## Thử lại các tiêu chí nghiệm thu

Để kiểm tra riêng Gateway, chạy `docker compose build gateway`. Bộ test khởi động Gateway với năm đích HTTP độc lập, kiểm tra đường dẫn đến từng service, danh tính và nội dung request Check-in, cùng các origin được phép gọi từ trình duyệt. Các test này chạy được trước khi nhận URL thật của các thành viên.

```powershell
docker compose exec -T fixtures python /stubs/test_checkin.py
./scripts/test-gateway.ps1
./scripts/test-recovery.ps1
./scripts/test-recovery.ps1 -LostReply
```

Build image Check-in chạy toàn bộ JUnit. Test đầu gửi song song qua mạng nội bộ vào Check-in và kiểm tra SQL-backed idempotency. Test thứ hai đi qua Gateway. Hai lệnh phục hồi dùng Progress stub của Compose:

- Chạy mặc định để dừng stub, kiểm tra SQL đã lưu check-in, bật stub rồi chờ worker đồng bộ.
- Chạy với `-LostReply` để thử trường hợp stub đã ghi nhận check-in nhưng kết nối bị đóng trước khi trả kết quả. Tình huống này chỉ tác động tới user riêng của lần thử. Nếu vừa cập nhật mã stub trên một stack đang chạy, chạy `docker compose restart progress-fixture` để nạp lại.

Cả hai bài kiểm tra đều yêu cầu SQL báo SYNCED sau ít nhất hai lần gửi và phía nhận có đúng một bản ghi cùng checkInId. Để chạy Postman, làm theo [kịch bản 12 bước và 7 lỗi](docs/demo.md) với [collection](postman/HeritageQuest.postman_collection.json).

## Dữ liệu và phục hồi
Nếu worker dừng giữa lần gửi cuối, SQL vẫn giữ checkInId và số lần đã nhận xử lý. Khi hết thời hạn giữ bản ghi (30 giây), worker tiếp theo chuyển bản ghi đã dùng đủ 6 lượt sang REVIEW để đối chiếu với Progress. Bản ghi cũ có số lượt lớn hơn 6 cũng đi theo quy trình này. Chạy `./scripts/test-progress-lease.ps1` trên Compose demo để thử cả trường hợp còn một lượt và đã hết lượt.

Để tìm các check-in cần đối soát trong SQL Server:

```sql
SELECT checkInId, userId, tourId, questId, verifiedAt, tries
FROM HQ_CheckIn.dbo.CheckIns
WHERE syncState = 'REVIEW'
ORDER BY verifiedAt, checkInId;
```

SQL Server giữ dữ liệu của năm dịch vụ trong volume. Check-in dùng login hq_checkin, chỉ đọc/ghi HQ_CheckIn. db-init tạo DB và schema theo cách chạy lại được. Dùng `docker compose down` để dừng. Giữ .env đi cùng volume.

Mỗi (userId, Idempotency-Key) lưu fingerprint của request đã chuẩn hóa, HTTP status và nguyên response. Khóa ứng dụng theo user trong transaction ngăn hai request cùng tạo check-in. Unique (userId, tourId, questId) bảo vệ khi dùng key khác. Lỗi 5xx tạm thời không giữ key. Chỉ các yêu cầu qua bước parse/validate mới có bản ghi quyết định nghiệp vụ.

Check-in hợp lệ và việc cần gửi Progress nằm trong cùng row. Worker nhận lease 30 giây, gửi checkInId làm Idempotency-Key. Timeout kết nối 2 giây, đọc 3 giây. Lỗi tạm thời dùng backoff 2, 4, 8, 16, 32 giây; lần thất bại thứ sáu chuyển REVIEW. Lỗi 4xx từ Progress chuyển REVIEW để đối soát. Sau khi sửa nguyên nhân, kiểm tra receipt phía Progress theo checkInId. Nếu sự kiện chưa được xử lý, người vận hành cập nhật đúng row theo ID:

```sql
UPDATE HQ_CheckIn.dbo.CheckIns
SET tries=0, nextTry=SYSUTCDATETIME(), syncState='PENDING'
WHERE checkInId=@checkInId AND syncState='REVIEW';
```

Nếu đã xử lý, đối chiếu user, tour, quest, POI và số điểm với chủ Progress trước khi đánh dấu SYNCED. Việc gửi lại luôn giữ nguyên checkInId.

## Cấu hình dịch vụ

Dùng `./scripts/test-poi.ps1` trên project mặc định để gọi API geofence từ mạng Check-in. Với project web, dùng `./scripts/test-journey.ps1`. Địa chỉ nội bộ lần lượt là `http://poi:8081`, `http://tour:8082`, `http://progress:8083` và `http://reward-service:8085`. Gateway chỉ chuyển tiếp API công khai. Có thể cấu hình `POI_URL` và `TOUR_URL` trong `.env` cho backend tương thích, sau đó chạy lại lệnh triển khai. Web cần các API danh sách, tham gia và đọc nội dung trong [tài liệu catalog](docs/catalog.md).

## Quyết định và bàn giao
- [Contract v1 gốc](docs/API_CONTRACT_V1.md) và [điểm cần chốt](docs/contract-issues.md).
- [Bốn sơ đồ](docs/architecture.md), [giả định và giới hạn GPS](docs/assumptions.md), [phụ thuộc và người phụ trách](docs/blockers.md).
- Ngưỡng mặc định: sai số ≤ 50 m, tuổi mẫu ≤ 120 giây, cho phép đồng hồ nhanh tối đa 15 giây. Có thể đặt HQ_MAX_ACCURACY, HQ_MAX_AGE, HQ_FUTURE_SKEW cho container Check-in. Backend tự tính khoảng cách, lấy tâm và bán kính từ POI, điểm từ Tour. GPS spoofing vẫn có thể vượt qua kiểm tra.
- TOURIST hoặc ADMIN được check-in. ORGANIZER hoặc ADMIN quản lý POI và tour. Chỉ ADMIN quản lý huy hiệu. Gateway giới hạn 120 request/phút/user trên mỗi instance sau xác thực.
