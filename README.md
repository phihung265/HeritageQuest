# HeritageQuest · Check-in và tích hợp
Web tích hợp dùng Gateway, Check-in, Progress, Reward và SQL Server qua Docker Compose. Check-in và Gateway build bằng JDK 21, chạy bằng Temurin JRE 25. Tour và POI hiện dùng dữ liệu mẫu. Xem [hướng dẫn Reward](reward-service/README.md).

## Môi trường web chung của nhóm

Từ thư mục repo trên máy có Docker Compose 2.24.4 trở lên và PowerShell, chạy:

```powershell
./scripts/deploy-web.ps1
```

Mở [HeritageQuest](http://localhost:5180) và bấm **Vào trải nghiệm**. Mỗi lần bấm, Gateway cấp một phiên khách TOURIST riêng có hiệu lực một giờ. Để dùng lại một mã người dùng cụ thể, chọn **Dùng JWT có sẵn** và nhập token từ lệnh dưới đây. Khi deploy lên tên miền, web dùng chế độ nhập JWT. Tour và POI dùng fixture mặc định; có thể cấu hình `TOUR_URL` và `POI_URL` trong `.env` khi nhận service thật.

```powershell
./scripts/token.ps1 -UserId ('tourist-' + [guid]::NewGuid())
```

Script tạo secret cho lần chạy đầu, build phiên bản trong checkout hiện tại và chờ các API sẵn sàng. Chạy lại cùng lệnh sau khi cập nhật mã. Project Compose `heritagequest-web` có volume SQL riêng. Giữ file `.env` trên máy deploy cùng với volume của project. Cổng web local có thể đổi bằng `HQ_WEB_PORT` trong `.env`.

**Để cả nhóm truy cập qua HTTPS**, chạy cùng lệnh trên máy chủ Docker của nhóm. Trỏ DNS của tên miền tới máy chủ, cho phép kết nối TCP đến cổng 80 và 443, rồi thêm `HQ_DOMAIN=ten-mien-cua-nhom` vào `.env` (dùng tên miền đầy đủ). Script bật Caddy để cấp và gia hạn chứng chỉ, cấu hình origin cho Gateway và kiểm tra web tại địa chỉ HTTPS. Dữ liệu chứng chỉ được lưu trong volume của Caddy.

Xem trạng thái và log từ thư mục repo:

```powershell
$stack = @('compose','-p','heritagequest-web','-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','--profile','https')
docker @stack ps -a
docker @stack logs --tail 80 web gateway checkin progress reward-service
```

Để kiểm tra sau khi deploy, chạy `./scripts/test-reward-handoff.ps1 -Web`. Script tạo một khách thử, gửi cùng check-in hai lần qua cổng web và kiểm tra tài khoản nhận đúng 50 điểm.

## Khởi động bản demo với fixture

Để thử GPS trên điện thoại ngay, mở [bản mô phỏng HeritageQuest trên Sites](https://heritagequest-gps-nhom4.hiro-hazakur-5097.chatgpt.site). Chọn **Trong vùng** hoặc **Ngoài vùng** rồi bấm **Check-in**. Kết quả được tính trong trình duyệt. Các bước dưới đây chạy bản tích hợp có Gateway, SQL Server và Check-in Service.

Cần Docker Desktop chạy Linux containers, PowerShell và mạng để tải image, dependency và lớp bản đồ OpenStreetMap. Từ thư mục dự án:

```powershell
./scripts/setup.ps1
docker compose up -d --build
docker compose ps -a
./scripts/token.ps1 -UserId ('tourist-'+[guid]::NewGuid())
```

Chạy setup một lần để tạo .env. Chờ SQL healthy, db-init thoát 0 và log Gateway báo Started. Mở [màn hình check-in](http://localhost:5173) và dán JWT. Gateway nghe tại http://localhost:8080. Token HS256 có hiệu lực một giờ, issuer heritagequest, audience heritagequest-api. Script cấp token dành cho người vận hành demo. Giao diện giữ token trong bộ nhớ của tab. Khi đổi WEB_PORT, đặt UI_ORIGIN trùng origin mới.

## Chạy với Progress Service

Chạy lại `./scripts/setup.ps1` để bổ sung mật khẩu Progress và Reward còn thiếu trong `.env`. Từ thư mục repo, chạy:

```powershell
docker compose -f compose.yaml -f compose.progress.yaml up -d --build
```

Khi các service đã khởi động, chạy `./scripts/test-progress.ps1` để gửi lại cùng một check-in qua Gateway và kiểm tra Progress ghi nhận một nhiệm vụ hoàn thành với 50 điểm.

Cấu hình này nối Check-in và Gateway với Progress tại `http://progress:8083`. Job `progress-init` tạo schema, dữ liệu mẫu và tài khoản ứng dụng trên SQL Server của stack. Dùng JWT của cùng người dùng để gọi `GET /api/v1/progress/tours/tour-101` qua Gateway sau khi check-in. Progress gửi yêu cầu trao thưởng tới `http://reward-service:8085` mặc định. Xem điểm và huy hiệu qua Gateway ở `GET /api/v1/rewards/me`. Các bài thử phục hồi dùng fixture bên dưới chạy với `compose.yaml` mặc định.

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

SQL Server giữ năm DB logic trong volume. Check-in dùng login hq_checkin, chỉ đọc/ghi HQ_CheckIn. db-init tạo DB và schema theo cách chạy lại được. Dùng `docker compose down` để dừng. Giữ .env đi cùng volume.

Mỗi (userId, Idempotency-Key) lưu fingerprint của request đã chuẩn hóa, HTTP status và nguyên response. Khóa ứng dụng theo user trong transaction ngăn hai request cùng tạo check-in. Unique (userId, tourId, questId) bảo vệ khi dùng key khác. Lỗi 5xx tạm thời không giữ key. Chỉ các yêu cầu qua bước parse/validate mới có bản ghi quyết định nghiệp vụ.

Check-in hợp lệ và việc cần gửi Progress nằm trong cùng row. Worker nhận lease 30 giây, gửi checkInId làm Idempotency-Key. Timeout kết nối 2 giây, đọc 3 giây. Lỗi tạm thời dùng backoff 2, 4, 8, 16, 32 giây; lần thất bại thứ sáu chuyển REVIEW. Lỗi 4xx từ Progress chuyển REVIEW để đối soát. Sau khi sửa nguyên nhân, kiểm tra receipt phía Progress theo checkInId. Nếu sự kiện chưa được xử lý, người vận hành cập nhật đúng row theo ID:

```sql
UPDATE HQ_CheckIn.dbo.CheckIns
SET tries=0, nextTry=SYSUTCDATETIME(), syncState='PENDING'
WHERE checkInId=@checkInId AND syncState='REVIEW';
```

Nếu đã xử lý, đối chiếu user, tour, quest, POI và số điểm với chủ Progress trước khi đánh dấu SYNCED. Việc gửi lại luôn giữ nguyên checkInId.

## Thay stub bằng service thật

**Kiểm tra dữ liệu với Quang Huy.** Chạy `./scripts/test-tour.ps1` để kiểm tra TOUR_URL hiện tại. Dùng `-BaseUrl` kèm URL Quang Huy bàn giao để thử service thật trước khi thay cấu hình. Mặc định script kiểm tra user usr-888 đã tham gia tour-101, quest-201 đang hoạt động và trỏ tới poi-001. Có thể truyền TourId, QuestId, UserId và ExpectedPoiId khác theo bộ dữ liệu nhóm thống nhất.

**Lần ráp đầu với POI.** Nhờ Long cung cấp base URL và một POI đang hoạt động. Từ thư mục repo, chạy `./scripts/test-poi.ps1 -BaseUrl http://host.docker.internal:8081 -PoiId poi-001` (thay cổng ví dụ bằng cổng thực). Lệnh gọi API geofence từ mạng Docker và in tọa độ, bán kính để đối chiếu. Chạy `./scripts/test-poi.ps1` để kiểm tra URL mà Check-in đang dùng. Khi kết quả đúng với dữ liệu của Long, đặt POI_URL trong .env, nạp lại cấu hình như dưới đây, rồi thử check-in ngoài vùng và trong vùng. Giữ Tour và Progress ở stub trong lần ráp này.

Đặt TOUR_URL, POI_URL và PROGRESS_URL trong .env trỏ tới base URL mà container truy cập được (Docker DNS trên mạng dùng chung hoặc host.docker.internal cho service chạy trên host). Chạy `docker compose up -d checkin gateway` để nạp cấu hình. Không public API /internal. Từng chủ service cung cấp image, migration, cấu hình đăng nhập DB riêng và fixture khớp nhau trước buổi ráp hệ thống. URL public POI cho màn hình demo là GET /api/v1/pois/poi-001. Màn hình mẫu dùng tour-101 và quest-201.

## Quyết định và bàn giao
- [Contract v1 gốc](docs/API_CONTRACT_V1.md) và [điểm cần chốt](docs/contract-issues.md).
- [Bốn sơ đồ](docs/architecture.md), [giả định và giới hạn GPS](docs/assumptions.md), [phụ thuộc và người phụ trách](docs/blockers.md).
- Ngưỡng mặc định: sai số ≤ 50 m, tuổi mẫu ≤ 120 giây, cho phép đồng hồ nhanh tối đa 15 giây. Có thể đặt HQ_MAX_ACCURACY, HQ_MAX_AGE, HQ_FUTURE_SKEW cho container Check-in. Backend tự tính khoảng cách, lấy tâm và bán kính từ POI, điểm từ Tour. GPS spoofing vẫn có thể vượt qua kiểm tra.
- Đề xuất lỗi và quyền ở Gateway: TOURIST hoặc ADMIN check-in; ORGANIZER hoặc ADMIN quản trị POI/Tour/Quest/Reward qua scope tương ứng. Backend chủ tài nguyên cần kiểm tra quyền sở hữu. Gateway giới hạn 120 request/phút/user trên mỗi instance sau xác thực.
