# HeritageQuest · Nhóm 4

**Bảo vệ chiều 24/12/2026** · [Phân vai, cách chạy và phương án dự phòng](docs/thi-24-12.md) · [Slide](docs/HeritageQuest.pptx) · [Câu hỏi phản biện](docs/defense.md)

[Chạy thử trên Internet](https://hanoi.heritagequest-vn.workers.dev) · [Vận hành, backup và rollback](docs/operations.md) · [Tiến độ và bằng chứng kiểm thử](PROJECT_STATUS.md)

Bản Internet chạy React, Cloudflare Workers và D1. Dữ liệu độc lập với bản Docker phục vụ môn học. Kiến trúc Docker được mô tả bên dưới.

Để đổi tuyến, mở **Hành trình của bạn**, chọn tên tour hoặc dùng phím mũi tên và Enter. Nhấn Esc để hủy. Có thể gõ tên không dấu khi danh sách đang mở. Nếu mất mạng, tour đang xem được giữ nguyên để bạn thử lại.

Nhóm có **5 thành viên, mỗi người phụ trách một dịch vụ nghiệp vụ**. React gọi API Gateway. Gateway là hạ tầng chung, tích hợp [mô-đun Auth](docs/auth.md) trong cùng tiến trình WebFlux để quản lý tài khoản, kiểm tra phiên và định tuyến.

| Dịch vụ nghiệp vụ | Phụ trách | Địa chỉ trong Docker | Database |
|---|---|---|---|
| POI Content | Kim Hải Long | `poi:8081` | HQ_POIContent |
| Tour & Quest | Nguyễn Quang Huy | `tour:8082` | HQ_TourQuest |
| Check-in | Hoàng Nguyễn Phi Hùng | `checkin:8080` | HQ_CheckIn |
| Progress | Đào Danh Huy | `progress:8083` | heritage_progress |
| Reward | Hoàng Tùng Lâm | `reward-service:8085` | HQ_Reward |

Hoàng Nguyễn Phi Hùng phụ trách thêm Gateway (`gateway:8080`). Mô-đun Auth trong Gateway sử dụng `HQ_Auth`. Cấu hình web chạy 8 container thường trực gồm 5 dịch vụ nghiệp vụ, Gateway, web và SQL Server 2022. Hai tác vụ `db-init` và `progress-init` kết thúc sau khi khởi tạo dữ liệu.

Mỗi dịch vụ có một dự án Maven, Dockerfile, bộ test, tài khoản SQL và database riêng. [POI](poi) và [Tour](tour) biên dịch độc lập. Các dịch vụ phối hợp qua HTTP. Cả năm dùng chung một máy chủ SQL Server.

Để nghiệm thu, dùng cấu hình web đầy đủ bên dưới. Lệnh `docker compose up` với riêng `compose.yaml` dành cho thử nghiệm có dịch vụ giả lập. [Kịch bản bảo vệ theo từng người](docs/defense.md) · [Đánh giá triển khai Internet](docs/hosting.md)

## Nghiệm thu nhanh

Xem [hướng dẫn demo 10 phút](DEMO_GUIDE.md) và [tự đánh giá](docs/self-assessment.md). Trên máy có Docker Compose, PowerShell 7 và Node.js 22, chạy `./scripts/test-course.ps1 -Recovery`. Script tạo project thử và volume riêng, kiểm tra đăng nhập, hành trình, quản lý POI và Tour, ngắt từng dịch vụ rồi gỡ container và mạng thử. Volume SQL được giữ lại. Bỏ `-Recovery` nếu chỉ cần kiểm tra nghiệp vụ. Thêm `-KeepRunning` để giữ bản thử trên cổng 15183.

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

Mở [HeritageQuest](http://localhost:5180). Chọn **Đăng nhập** để dùng email và mật khẩu hoặc đăng ký. Chọn **Vào trải nghiệm** để chơi ngay. Trong phiên khách, vào **Khách → Đăng ký và giữ tiến độ** trước khi đăng xuất. Xem [hướng dẫn tài khoản](docs/auth.md) để đổi mật khẩu và cấp vai trò.

Chọn tour → **Vào trải nghiệm → Tham gia hành trình → Giả lập vị trí**. Trên Docker tại localhost, bấm **Check-in** để gửi tọa độ mẫu của chặng qua Gateway, lưu tiến độ và nhận điểm trên máy thử. Trên web công khai, **Check-in thử** cho phép đi tiếp trong phiên tập, không gửi tọa độ mẫu hay cộng điểm vào tài khoản. **Về hành trình thật** khôi phục tiến độ đã lưu. Dùng **Bản đồ → Thử trên bản đồ** để kéo ghim và phát tuyến mà không ghi nhận lượt thăm.

Để ghi nhận thật, bấm **Tham gia hành trình**, **Lấy vị trí** rồi **Check-in** tại di tích. Khi tiến độ đồng bộ, trang mở bài đọc. Bấm **Đến chặng tiếp theo** để đi tiếp. Tải lại trang sẽ khôi phục phiên còn hiệu lực. Tài khoản mẫu `usr-888` đã hoàn thành chặng đầu Văn Miếu từ dữ liệu khởi tạo.

| Hành trình | Nhiệm vụ | Tổng điểm |
|---|---|---:|
| Văn Miếu – Quốc Tử Giám | quest-201 đến quest-204 | 180 |
| Hoàng thành Thăng Long | quest-211 đến quest-213 | 140 |
| Chùa Một Cột | quest-221 và quest-222 | 90 |

Để quản lý điểm, người vận hành cấp vai trò theo [hướng dẫn](docs/auth.md). Người tổ chức sửa điểm mình sở hữu, quản trị viên quản lý mọi điểm. Xem [hướng dẫn POI và Tour](docs/catalog.md).

Script tạo secret cho lần chạy đầu, build phiên bản trong checkout hiện tại và chờ các API sẵn sàng. Chạy lại cùng lệnh sau khi cập nhật mã. Project Compose `heritagequest-web` có volume SQL riêng. Giữ file `.env` trên máy deploy cùng với volume của project. Cổng web local có thể đổi bằng `HQ_WEB_PORT` trong `.env`.

**Cho buổi thực hành nội bộ qua HTTPS**, chỉ dùng máy chủ của nhóm với dữ liệu thử và kiểm soát truy cập. Script demo dùng SQL Server Developer và cấu hình phục vụ môn học. Khi triển khai thật, dùng [hướng dẫn production](docs/operations.md) với môi trường bí mật riêng, Express, kiểm tra phiên và GPS thật. Với bản thực hành, chạy cùng lệnh trên máy chủ Docker của nhóm. Trỏ DNS của tên miền tới máy chủ, cho phép kết nối TCP đến cổng 80 và 443, rồi thêm `HQ_DOMAIN=ten-mien-cua-nhom` vào `.env` (dùng tên miền đầy đủ). Script bật Caddy để cấp và gia hạn chứng chỉ, cấu hình origin cho Gateway và kiểm tra web tại địa chỉ HTTPS. Dữ liệu chứng chỉ được lưu trong volume của Caddy.

Xem trạng thái và log từ thư mục repo:

```powershell
$stack = @('compose','-p','heritagequest-web','-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','--profile','https')
docker @stack ps -a
docker @stack logs --tail 80 web gateway poi tour checkin progress reward-service
```

Chạy `./scripts/test-journey.ps1` để thử cả 9 nhiệm vụ trên cổng 5180. Khi đổi cổng, thêm `-BaseUrl http://127.0.0.1:PORT`. Kịch bản tạo khách mới, kiểm tra thứ tự, chống cộng trùng, 12 lượt mở khóa, 410 điểm và huy hiệu. Các tài khoản kiểm thử có thể xuất hiện trong bảng xếp hạng demo.

Để thử riêng Reward, chạy `./scripts/test-reward-handoff.ps1 -Web`. Script tạo một khách thử, gửi cùng check-in hai lần qua cổng web và kiểm tra tài khoản nhận đúng 50 điểm.

## Bản kiểm tra lỗi với Tour và Progress giả lập

[Bản thử công khai trên Sites](https://heritagequest-hanoi.hiro-hazakur-5097.chatgpt.site) dùng Workers và D1 với dữ liệu riêng. Khi báo cáo kiến trúc SOA, dùng bản Docker ở cổng 5180. [Website chính](https://hanoi.heritagequest-vn.workers.dev) có đăng nhập email riêng. Các bước dưới đây chạy bản tích hợp có Gateway, SQL Server và Check-in Service.

Cần Docker Desktop chạy Linux containers, PowerShell và mạng để tải image, dependency và lớp bản đồ OpenStreetMap. Từ thư mục dự án:

```powershell
./scripts/setup.ps1
docker compose up -d --build
docker compose ps -a
```

Chạy setup để bổ sung khóa trong `.env`. Khi SQL và các dịch vụ sẵn sàng, mở [màn hình check-in](http://localhost:5173) và dùng email hoặc chế độ khách. Gateway nghe tại http://localhost:8080. Script tạo token chỉ dành cho kiểm thử API. Khi đổi WEB_PORT, đặt UI_ORIGIN trùng origin mới.

## Chạy đủ năm dịch vụ trên cổng 5173 và 8080

Chạy lại `./scripts/setup.ps1` để bổ sung mật khẩu Progress và Reward còn thiếu trong `.env`. Từ thư mục repo, chạy:

```powershell
docker compose -f compose.yaml -f compose.progress.yaml up -d --build
```

Khi các service đã khởi động, chạy `./scripts/test-progress.ps1` để gửi lại cùng một check-in qua Gateway và kiểm tra Progress ghi nhận một nhiệm vụ hoàn thành với 50 điểm.

Cấu hình này thay Tour giả lập bằng Tour tại `http://tour:8082`, nối Check-in và Gateway với Progress tại `http://progress:8083`. Job `progress-init` tạo schema, dữ liệu mẫu và tài khoản ứng dụng trên SQL Server của stack. Dùng JWT của cùng người dùng để gọi `GET /api/v1/progress/tours/tour-101` qua Gateway sau khi check-in. Progress gửi yêu cầu trao thưởng tới `http://reward-service:8085` mặc định. Xem điểm và huy hiệu qua Gateway ở `GET /api/v1/rewards/me`. Các bài thử phục hồi dùng fixture bên dưới chạy với `compose.yaml` mặc định.

Chạy `./scripts/test-reward-handoff.ps1` để kiểm tra cùng một check-in gửi hai lần chỉ cấp 50 điểm. Trên [stack thử riêng](docs/acceptance.md), chạy `./scripts/test-reward-handoff.ps1 -Web -Project hq-course-test -Recovery` để tạm dừng Reward, gửi check-in, khởi động lại Reward và chờ Progress tự gửi lại. Progress quét các bản ghi đến hạn mỗi 5 giây. Sau khi gửi lỗi, từng bản ghi phải đợi lần lượt 1, 5, 15 và 60 phút. Lần thất bại thứ năm chuyển sang `DEAD`. Nếu Progress dừng sau khi ghi giao dịch và chưa gửi lần đầu, hàng chờ có thể tiếp quản sau 30 giây.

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

SQL Server giữ dữ liệu của năm dịch vụ và tài khoản Gateway trong cùng volume. Check-in dùng login hq_checkin, chỉ đọc/ghi HQ_CheckIn. db-init tạo DB và schema theo cách chạy lại được. Dùng `docker compose down` để dừng. Giữ .env đi cùng volume.

Mỗi (userId, Idempotency-Key) lưu fingerprint của request đã chuẩn hóa, HTTP status và nguyên response. Khóa ứng dụng theo user trong transaction ngăn hai request cùng tạo check-in. Unique (userId, tourId, questId) bảo vệ khi dùng key khác. Lỗi 5xx tạm thời không giữ key. Chỉ các yêu cầu qua bước parse/validate mới có bản ghi quyết định nghiệp vụ.

Check-in hợp lệ và việc cần gửi Progress nằm trong cùng row. Worker nhận lease 30 giây, gửi checkInId làm Idempotency-Key. Timeout kết nối 2 giây, đọc 3 giây. Lỗi tạm thời dùng backoff 2, 4, 8, 16, 32 giây; lần thất bại thứ sáu chuyển REVIEW. Lỗi 4xx từ Progress chuyển REVIEW để đối soát. Sau khi sửa nguyên nhân, kiểm tra receipt phía Progress theo checkInId. Nếu sự kiện chưa được xử lý, người vận hành cập nhật đúng row theo ID:

```sql
UPDATE HQ_CheckIn.dbo.CheckIns
SET tries=0, nextTry=SYSUTCDATETIME(), syncState='PENDING'
WHERE checkInId=@checkInId AND syncState='REVIEW';
```

Nếu đã xử lý, đối chiếu user, tour, quest, POI và số điểm với chủ Progress trước khi đánh dấu SYNCED. Việc gửi lại luôn giữ nguyên checkInId.

## Cấu hình dịch vụ

Dùng `./scripts/test-poi.ps1` trên project mặc định để gọi API geofence từ mạng Check-in. Với project web, dùng `./scripts/test-journey.ps1`. Địa chỉ nội bộ lần lượt là `http://poi:8081`, `http://tour:8082`, `http://progress:8083` và `http://reward-service:8085`. Gateway xử lý Auth và tổng hợp danh mục công khai tại `/api/v1/explore`. Các API nghiệp vụ đi qua Gateway tới năm dịch vụ. Có thể cấu hình `POI_URL` và `TOUR_URL` trong `.env` cho backend tương thích, sau đó chạy lại lệnh triển khai. Web cần các API danh sách, tham gia và đọc nội dung trong [tài liệu catalog](docs/catalog.md).

## Quyết định và bàn giao
- [Contract v1 gốc](docs/API_CONTRACT_V1.md) và [điểm cần chốt](docs/contract-issues.md).
- [Sơ đồ kiến trúc](docs/architecture.md), [giả định và giới hạn GPS](docs/assumptions.md), [phụ thuộc và người phụ trách](docs/blockers.md).
- Ngưỡng mặc định: sai số ≤ 50 m, tuổi mẫu ≤ 120 giây, cho phép đồng hồ nhanh tối đa 15 giây. Có thể đặt HQ_MAX_ACCURACY, HQ_MAX_AGE, HQ_FUTURE_SKEW cho container Check-in. Backend tự tính khoảng cách, lấy tâm và bán kính từ POI, điểm từ Tour. GPS spoofing vẫn có thể vượt qua kiểm tra.
- TOURIST hoặc ADMIN được check-in. ORGANIZER hoặc ADMIN quản lý POI và tour. Chỉ ADMIN quản lý huy hiệu. Gateway giới hạn 120 request/phút/user trên mỗi instance sau xác thực.
