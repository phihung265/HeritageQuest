# Vận hành HeritageQuest

[Điều kiện triển khai năm dịch vụ trên Internet](hosting.md) và [cách cập nhật một dịch vụ](defense.md).

## Hai môi trường độc lập

[Website chính](https://hanoi.heritagequest-vn.workers.dev) · [Sức khỏe](https://hanoi.heritagequest-vn.workers.dev/api/v1/health) · [Danh mục](https://hanoi.heritagequest-vn.workers.dev/api/v1/explore)

```mermaid
flowchart LR
    A[Trình duyệt] -->|HTTPS| B[Cloudflare]
    B --> C[Static Assets · React]
    B -->|/api/v1| D[Worker hanoi · Auth và 5 miền nghiệp vụ]
    D --> E[(D1 heritagequest-hanoi)]
    A -->|Bản đồ| F[OpenStreetMap]
```

Bản Internet dùng chung giao diện React và luồng người dùng. API chạy trong một Worker. POI, Tour, Check-in, Progress và Reward dùng chung D1. Docker giữ kiến trúc môn học với năm dịch vụ độc lập, Gateway chứa Auth và sáu CSDL SQL Server. Không sao chép tài khoản hoặc lịch sử từ SQL Server hay Sites sang D1. Tài khoản, phiên, mật khẩu và tiến độ không liên thông. GPS thật cần quyền truy cập vị trí. Ảnh từ thư mục images, không nhận tệp tải lên. Trên Workers, trường ảnh nhận đường dẫn nội bộ dạng /images/poi-001.jpg. Bản Java còn cho nhập URL ảnh HTTPS. Bản [Sites](https://heritagequest-hanoi.hiro-hazakur-5097.chatgpt.site) là demo dự phòng riêng, có [thời hạn hỗ trợ hosting hiện tại](https://help.openai.com/en/articles/20001339-creating-and-using-chatgpt-sites).

## Đánh giá hạ tầng ngày 21/12/2026

Giữ Java và SQL Server cho bản môn học. Tour, thứ tự chặng, thành viên, phiên và biên nhận có quan hệ chặt. Đặt chỗ và đánh giá ngoài phạm vi. Không cần truy vấn đường đi hay WebSocket. Check-in tính khoảng cách cho một chặng và dùng khóa chống gửi trùng. SQL chạy tác vụ nền chuyển thưởng. Trên D1, giao dịch ghi lượt thăm và trigger cấp thưởng thay thế tác vụ nền, không cần giữ tiến trình JVM. Không chia sẻ tài khoản giữa hai hệ thống. Ảnh đóng gói trong bản phát hành, không dùng filesystem tạm để lưu ảnh mới.

Worker hiện có phục vụ API và static assets trên HTTPS cùng miền. [Workers Free](https://www.cloudflare.com/products/workers/) cho phép bắt đầu không cần thẻ. Không có máy chủ tự quản phải bật. Không cam kết SLA 24/7 hay độ trễ cố định tại Việt Nam. Kiểm tra gói thực tế trước mỗi lần phát hành. Nếu vượt [giới hạn Worker](https://developers.cloudflare.com/workers/platform/limits/) hoặc [D1](https://developers.cloudflare.com/d1/platform/pricing/), API có thể bị từ chối tới lúc đặt lại quota ngày lúc 00:00 UTC. Hết dung lượng phải xử lý riêng, không tự bật trả phí. Dùng Metrics, D1 Analytics, lỗi Worker và health endpoint. Kiểm tra khi đạt 80% dung lượng hoặc hạn mức. Không tạo request định kỳ để giữ máy thức. Không có cảnh báo ngoài hệ thống đã xác nhận. Khi gián đoạn, giữ dữ liệu nguyên trạng, dùng Docker để trình diễn và ghi rõ hai nơi không liên thông.

[Neon Free](https://neon.com/docs/introduction/plans) không cần thẻ, 100 CU-giờ/tháng mỗi project và 1 GB Postgres. Có thể phải đánh thức compute sau thời gian nhàn rỗi. [Supabase Free](https://supabase.com/pricing) có thể dừng sau một tuần không hoạt động. Cả hai hợp với quan hệ và PostGIS, nhưng cần chuyển T-SQL, driver và cơ chế đồng thời, thử khôi phục và vẫn phải chạy Java. [Atlas Free](https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/) khoảng 0,5 GB, có thể tạm ngưng sau 30 ngày không kết nối. Cần đổi mô hình và tự quản bản sao lưu. Chưa kiểm chứng yêu cầu thẻ lúc đăng ký Supabase, Atlas hoặc Render cho tài khoản này. Không tạo tài nguyên mới. Ưu tiên export độc lập và thử restore thay vì dựa vào retention miễn phí. D1 Free có [Time Travel 7 ngày](https://developers.cloudflare.com/d1/platform/limits/).

## Vì sao chọn cách này

| Phương án | Khả năng và giới hạn chính | Quyết định |
|---|---|---|
| [SQL Server 2022](https://learn.microsoft.com/en-us/sql/sql-server/editions-and-components-of-sql-server-2022?view=sql-server-ver16) + Docker | Express tối đa 10 GB mỗi DB, bộ đệm khoảng 1,4 GB. Cần máy chủ riêng. Developer dành cho phát triển, kiểm thử | Giữ T-SQL, JDBC, JPA, Hikari, ràng buộc, khóa và backup sẵn có. Dùng Express cho triển khai nhỏ |
| PostgreSQL / MySQL | Giao dịch, khóa ngoại, chỉ mục, dump và restore tốt. Cần đổi dialect, lệnh khởi tạo, khóa ghi, driver và kiểm thử tương thích | Phù hợp khi có máy chủ ứng dụng và kế hoạch chuyển dữ liệu |
| [Neon](https://neon.com/docs/introduction/plans) / [Supabase](https://supabase.com/pricing) | PostgreSQL được quản lý. Neon Free 100 CU-giờ, 1 GB mỗi dự án. Supabase Free 500 MB, có thể tạm ngưng sau một tuần không hoạt động | Cần quản lý giới hạn kết nối qua pooler và vẫn cần hosting cho Java |
| [MongoDB Atlas](https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/) | Free khoảng 0,5 GB. Chuyển mô hình sang tài liệu, phải thiết kế lại uniqueness, quan hệ và backup | Ít lợi ích với lịch sử nhận thưởng, phiên và membership nhiều quan hệ |
| [Render Free](https://render.com/docs/free) | Web ngủ sau 15 phút không dùng, Postgres Free hết hạn sau 30 ngày | Khởi động lạnh đồng thời nhiều JVM, không thích hợp lưu trữ dài hạn |
| [Workers Free](https://developers.cloudflare.com/workers/platform/pricing/) + [D1](https://developers.cloudflare.com/d1/platform/pricing/) | 100.000 request động/ngày, CPU 10 ms/lần, [128 MB mỗi isolate](https://developers.cloudflare.com/workers/platform/limits/). 5 triệu hàng đọc và 100.000 hàng ghi mỗi ngày. 5 GB tổng, [500 MB mỗi DB](https://developers.cloudflare.com/d1/platform/limits/) | HTTPS workers.dev, [static assets](https://developers.cloudflare.com/workers/static-assets/billing-and-limitations/) do CDN phục vụ, D1 binding không cần mở cổng hay pool TCP. Chi phí mục tiêu 0 đồng trong Free |

Workers xử lý theo yêu cầu kể cả khi máy cá nhân tắt. Có thể khởi tạo isolate mới và chạm trần CPU. Không cam kết uptime hay độ trễ. Request thử từng đi qua SIN. Chưa đo trên mọi nhà mạng Việt Nam. Dữ liệu quan hệ được bảo vệ bằng khóa duy nhất, khóa ngoại và batch. Danh mục nhỏ dùng tài liệu JSON có revision, đọc cả danh mục mỗi lượt. Tách truy vấn theo id và phân trang trước khi tăng quy mô. Điểm được cộng từ check-in hợp lệ. Trigger visit_awards cấp huy hiệu trong cùng thao tác ghi. Đọc thành tích không ghi thêm dữ liệu. Không cần WebSocket, dịch vụ file hay máy chạy nền liên tục. Cron dọn tối đa 500 phiên hết hạn/ngày.

## Build và thử từ checkout sạch

Dùng Node 22.23 trở lên, npm, Git và Chrome. Chạy từ thư mục gốc bằng PowerShell 7. Cài Playwright ở thư mục công cụ riêng rồi đặt NODE_PATH trỏ đến node_modules nếu cần chạy kiểm thử trình duyệt.

```powershell
npm ci --prefix web
npm ci --prefix edge
npm run build --prefix web
npm run build --prefix edge
Set-Location edge
if (!(Test-Path .dev.vars)) {
  'AUTH_SECRET','PASSWORD_PEPPER' | ForEach-Object {
    "$_=" + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
  } | Set-Content .dev.vars -Encoding ascii
}
npx --no-install wrangler d1 migrations apply heritagequest-hanoi --local
npm run dev
```

Từ terminal khác ở gốc chạy `npm test --prefix edge` rồi `node scripts/test-edge-browser.cjs`. Test chạy với dữ liệu tổng hợp trên cổng 18771 và D1 local mới. Bài API cố ý chạm giới hạn đăng nhập ở cuối. Đợi 62 giây trước bài trình duyệt để bắt đầu cửa sổ mới. Khởi động lại Wrangler sau mỗi build thay thế thư mục dist. Bài responsive dùng `node scripts/test-responsive.cjs https://hanoi.heritagequest-vn.workers.dev chrome msedge firefox webkit`. Các lượt thử chức năng có ghi chỉ chạy trên DB thử. Thử trên URL công khai chỉ dùng tài khoản QA, không đưa điểm giả vào bảng xếp hạng.

## Phát hành Workers

1. Từ edge đăng nhập Wrangler, kiểm tra tài khoản bằng `npx wrangler whoami` và [xác minh Free](https://dash.cloudflare.com/?to=/:account/workers/plans). Nếu dựng môi trường khác, tạo D1 riêng với `npx wrangler d1 create heritagequest-hanoi --location apac`, đổi database_id, tên Worker, namespace hạn mức và URL kiểm thử. Không dùng binding production cho preview.
2. Sao lưu trước thay đổi. Kiểm tra `npx wrangler d1 migrations list heritagequest-hanoi --remote`. Đọc SQL, chỉ dùng migration tương thích ngược đã chạy trên bản sao. Áp dụng bằng `npx wrangler d1 migrations apply heritagequest-hanoi --remote`. Hai migration đầu tạo bảng rồi nạp nội dung Hà Nội một lần. Migration 0003 thêm mã biên nhận, chỉ mục và trigger cấp huy hiệu. Phải áp dụng trước khi cập nhật Worker. Có thể quay lại Worker cũ với schema mới. Trigger chỉ áp dụng cho lượt check-in mới. Không chạy lại seed thủ công.
3. Lần đầu, tạo hai giá trị ngẫu nhiên độc lập khác local cho AUTH_SECRET và PASSWORD_PEPPER trong file ngoài repo có quyền truy cập hạn chế. Dùng `npx wrangler deploy --secrets-file <đường-dẫn-riêng>`. Cất bản sao mã hóa vào kho khóa. Mất pepper làm tài khoản không đăng nhập lại được. Không dùng khóa dev hoặc đặt khóa vào VITE_*.
4. Các lần sau ghi nhận phiên bản ổn định bằng `npx wrangler deployments status --json`. Sau khi kiểm thử, dùng `npx wrangler deploy --keep-vars` rồi `node smoke.mjs`. Nếu lỗi, chạy `npx wrangler rollback <version-id>` và xác minh lại. [Rollback mã Worker](https://developers.cloudflare.com/workers/configuration/versions-and-deployments/rollbacks/) không hoàn tác D1.
5. Không chia sẻ thông tin đăng nhập. Trình duyệt dùng PBKDF2-SHA256 600.000 vòng với email chuẩn hóa. Kết quả có giá trị như mật khẩu, chỉ gửi qua HTTPS. Worker lưu HMAC có pepper, ký JWT 10 phút, kiểm tra role và phiên trong D1. Cookie Secure, HttpOnly, SameSite Strict xoay khi làm mới. Phiên khách tồn tại 7 ngày, thành viên 30 ngày kể từ lần làm mới gần nhất. API thay đổi tài khoản dùng X-HQ-Session khớp với cookie để tránh ghi nhầm phiên giữa các tab. Mật khẩu thô được kiểm tra độ dài ở UI. API trực tiếp chỉ xác thực định dạng dữ liệu đã dẫn xuất. Không có xác minh email, khôi phục mật khẩu qua email hoặc admin mặc định. Chỉ cấp quyền sau khi xác minh người sở hữu cùng userId qua kênh riêng. Trong D1 thực hiện cùng batch cập nhật role theo userId đã xác minh và thu hồi các sessions có owner tương ứng. Không cấp quyền chỉ dựa vào email.

## Theo dõi và phục hồi

- Quan sát Workers Metrics, lỗi, CPU, D1 rows read/written và dung lượng trong dashboard. Dùng `node edge/smoke.mjs` sau release và khi có sự cố. Không log token, mật khẩu hay GPS. [Rate limiting](https://developers.cloudflare.com/workers/runtime-apis/bindings/rate-limit/) theo IP mỗi điểm mạng là gần đúng, 20 lần/phút cho Auth và 180 cho nhóm API còn lại. Kiểm tra trước mốc 80% quota, giảm polling hoặc tạm dừng tác vụ không cần thiết. Không kích hoạt Paid. Chưa có cảnh báo ngoài hệ thống hoặc giám sát uptime độc lập.
- Khi timeout, mất mạng hoặc 503, kiểm tra health, triển khai gần nhất và quota. Giữ nguyên khóa Idempotency-Key và nội dung khi gửi lại cùng lượt check-in. Chờ phục hồi kết nối hoặc hạn mức. Nếu chính sách Free thay đổi, xuất D1 và thử phục hồi trước khi chuyển nền tảng.
- Khi website đang phục vụ người chơi, dùng `./scripts/backup-d1.ps1 -Directory D:/HQ-backups` từ gốc repo trên Windows với Node 22.23+, Wrangler đã đăng nhập và thư mục riêng ngoài repo. [Cloudflare xác nhận lệnh xuất D1 chặn truy vấn khác](https://developers.cloudflare.com/d1/best-practices/import-export-data/). Chỉ dùng `wrangler d1 export` trực tiếp trong cửa sổ bảo trì đã thông báo.
- Script đọc schema, lịch sử migration và 6 bảng ứng dụng trong một câu SELECT để lấy dữ liệu cùng thời điểm. Truy vấn vẫn tiêu thụ hạn mức đọc D1. Script kiểm tra số dòng, cột, khóa ngoại, trigger và dữ liệu sau khôi phục thử trong bộ nhớ rồi mã hóa bằng DPAPI và đối chiếu SHA-256. Không ghi SQL rõ ra đĩa. Dùng `./scripts/backup-d1.ps1 -VerifyFile <file.sql.dpapi>` với bản sao tin cậy. Chỉ so sánh SHA-256 giữa các bản sao cùng định dạng.
- Công cụ dành cho dữ liệu nhỏ của bài tập. Khi có thay đổi schema, cập nhật danh sách cột trong `scripts/snapshot-d1.cjs` và chạy `node scripts/test-snapshot-d1.cjs`. Quá 5.000 dòng mỗi bảng, vượt [giới hạn D1](https://developers.cloudflare.com/d1/platform/limits/) hoặc không khôi phục đủ thì script dừng, giữ bản sao cũ. Không tự động chuyển sang xuất toàn DB. Nếu cần, dùng cửa sổ bảo trì hoặc Time Travel. Khi kiểm thử, theo dõi đồng thời health, explore và phiên khách. Worker chỉ thử lại một lần cho lỗi đọc tạm thời trên health và explore. Không tự phát lại thao tác ghi hoặc trả dữ liệu giả khi D1 vẫn lỗi.
- DPAPI phụ thuộc tài khoản Windows và máy hiện tại. Để di chuyển máy, cần bản sao mã hóa độc lập và khóa phục hồi ở nơi riêng. Nếu cần giải mã để nhập vào DB mới, dùng lệnh dưới đây trên máy gốc, trong thư mục riêng ngoài repo được bảo vệ và xóa bản rõ sau khi xác minh.

```powershell
$archive = Read-Host 'Đường dẫn tuyệt đối của file .sql.dpapi'
./scripts/backup-d1.ps1 -VerifyFile $archive
$target = "$archive.$([guid]::NewGuid()).sql"
$bytes = [Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($archive), $null, 'CurrentUser')
[IO.File]::WriteAllBytes($target, $bytes)
```

- Nhập vào DB trống tách biệt với `wrangler d1 execute <db-mới> --remote --file <file.sql>`. Kiểm tra integrity_check, foreign_key_check, số dòng và đăng nhập thử trước khi đổi binding. [Time Travel](https://developers.cloudflare.com/d1/reference/time-travel/) cho phép khôi phục trong 7 ngày ở Free. Dừng ghi và sao lưu trạng thái hiện tại trước khi khôi phục đến một mốc cũ.
- [Workflow](../.github/workflows/verify.yml) chạy thử preview cô lập trong runner cho PR. Sau merge main, chỉ deploy nếu test đạt và không còn migration chờ. Rollback mã nếu smoke lỗi. Tại lần kiểm tra ngày 21/12, CI đã bật, phát hành tự động còn tắt. Khi cài đặt mới, đặt ngân sách [Actions](https://docs.github.com/en/billing/concepts/product-billing/github-actions) chặn chi phí vượt phần miễn phí. Sau đó mới bật biến HQ_ACTIONS_ENABLED=true. Tạo environment production giới hạn main, secrets CLOUDFLARE_ACCOUNT_ID và CLOUDFLARE_API_TOKEN riêng cho Workers Scripts Edit và D1 Read, xác nhận Workers Free rồi bật HQ_WORKERS_FREE=true. Không dùng OAuth cá nhân cho CI. Không có preview công khai trỏ vào DB thật.

## Docker đầy đủ

Cần Docker Compose hỗ trợ !override, PowerShell 7, máy chủ riêng và DNS nếu mở ra Internet. Dành cổng 80, 443 cho Caddy. Dùng file bí mật riêng và shell không có biến dev ghi đè. Đặt HQ_DOMAIN trong file, chỉ tên miền không kèm scheme. Giữ an toàn mạng Docker nội bộ vì JDBC đang tin chứng chỉ tự ký.

```powershell
$secrets = Read-Host 'Đường dẫn tuyệt đối ngoài repo cho file môi trường'
./scripts/setup.ps1 -Target $secrets
# Đặt HQ_DOMAIN trước bước kế tiếp
$dc = @('compose','--env-file',$secrets,'-p','heritagequest-prod','-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','-f','compose.production.yaml')
docker @dc config --quiet
docker @dc up -d --build --wait --wait-timeout 300
docker @dc ps
```

Cấu hình này đóng cổng SQL, tắt demo GPS và seed mẫu. Sau đăng ký và xác minh danh tính, dùng scripts/set-auth-role.ps1 với -Project heritagequest-prod -UserId và -Role ORGANIZER để tạo nội dung đầu tiên. Để công cụ cấp quyền đọc đúng biến Compose khi dùng file môi trường ngoài, đặt $env:COMPOSE_ENV_FILES bằng đường dẫn tuyệt đối của file trong phiên PowerShell sạch. Dùng -p hq-preflight-test, file bí mật thử, HQ_DOMAIN=localhost và thêm -f compose.preview.yaml cho HTTPS thử cổng 17443. Chạy `node scripts/test-production.cjs` trên stack thử này.

Trước nâng cấp dừng các bên ghi bằng `docker @dc stop edge web gateway checkin progress poi tour reward-service`. Khi chỉ còn sqlserver chạy, dùng `./scripts/database.ps1 -Project heritagequest-prod -Action Backup -Directory <thư-mục-mới>`. Khởi động lại stack sau sao lưu. Restore vào project mới có volume mới và chỉ chạy sqlserver, dùng -Action Restore với thư mục backup và tên project mới. Công cụ từ chối đè DB, kiểm tra SHA-256, VERIFYONLY, CHECKDB. Khởi chạy db-init và progress-init để ghép lại tài khoản SQL rồi mới mở ứng dụng. Nếu nâng cấp lỗi, dùng checkout phiên bản ổn định với DB tương thích hoặc chuyển sang bản phục hồi đã kiểm tra. Không xóa volume khi rollback.
