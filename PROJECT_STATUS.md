# HeritageQuest · Nghiệm thu năm dịch vụ, 21/12/2026

Mở [demo 10 phút](DEMO_GUIDE.md), [bảng tự đánh giá](docs/self-assessment.md) và [ca nghiệm thu](docs/acceptance.md). Xem kết quả theo commit trên [GitHub Actions](https://github.com/phihung265/HeritageQuest/actions).

## Rà soát F00–F08 sau PR #12

- T27–T30 kiểm tra bài đọc dùng chung giữa hai tour, lịch sử sau lỗi 503, sao chép tour khi cập nhật hồ sơ và giới hạn huy hiệu. Xem [quy ước tích hợp](docs/contract-issues.md).
- Khi chạy nhiều lần, các mạng của project thử đã dừng có thể chiếm hết dải địa chỉ Docker. [test-course](scripts/test-course.ps1) kiểm tra project, mạng và volume trước khi tạo. Mặc định script gỡ container và mạng thử khi kết thúc, giữ volume SQL. Với `-KeepRunning`, người chạy giữ cả project để kiểm tra tiếp.

## Bản Docker của môn học

- Năm thư mục POI, Tour, Check-in, Progress và Reward build độc lập. Gateway chứa Auth. Có năm database nghiệp vụ và một database Auth trên một SQL Server. Database Progress cũ vẫn được giữ nếu đã tồn tại.
- POI và Tour trước đây dùng hai profile của cùng ứng dụng catalog. Tách mã đang phục vụ API tích hợp ra `poi/` và `tour/`. Mã JPA thực hành trước đó ở `e29b43c:tour`. Xem lại bằng `git ls-tree -r e29b43c -- tour`. Không cộng các test của bản JPA cũ vào số liệu mới.
- Đã sao lưu bảy database, đối chiếu SHA-256 và phục hồi thử trên project riêng. So khớp 22 bảng với 559 dòng ở lần kiểm tra. Không đổi schema trong đợt này. Dữ liệu nhận dạng, bản sao SQL và khóa cấu hình nằm ngoài Git.
- 106 ca Java, 5 OpenAPI với 38 thao tác, 20 request Postman và 23 xác nhận. Các tuyến mẫu có 4, 3 và 2 chặng. Tổng điểm lần lượt là 180, 140 và 90. Kiểm tra đăng nhập khi tạm dừng SQL trả 503 có kiểm soát và phục hồi cùng phiên. Chỉ gây gián đoạn trên project QA.
- Trong lần thử ngắt Reward, một yêu cầu ghi thành công nhưng quá thời gian đọc 5 giây. Progress chưa ghi nhận kết quả trước hạn kiểm thử. Đổi chu kỳ tìm bản ghi đến hạn từ 300 xuống 5 giây, giữ các khoảng chờ 1, 5, 15 và 60 phút. Trì hoãn việc tiếp quản bản ghi mới 30 giây để nhường lượt gửi đầu tiên cho controller. Đối soát lại bản ghi QA cũ bằng cùng khóa, trạng thái SENT sau lần gửi thứ ba, đúng một giao dịch 50 điểm.
- Giao diện hiện số kết quả lọc, có nút trở về toàn bộ địa điểm và khôi phục focus tìm kiếm. Vùng chạm bốn liên kết chân trang cao 44 px. Chạy 30 cấu hình viewport trên Chrome, Firefox và WebKit. Chưa thử trên điện thoại thật tại di tích.

## Giới hạn và phát hành

[Website](https://hanoi.heritagequest-vn.workers.dev) dùng Workers/D1 độc lập với SQL. Chỉ dùng Docker để xác minh kiến trúc môn học. CI chạy preview riêng trên PR. Không coi bản tích hợp đã phát hành khi chưa đối chiếu review, commit trên main, ngân sách và phiên bản đang chạy. Chưa tìm thấy máy chủ miễn phí đã xác minh chạy được cả stack, xem [hạ tầng](docs/hosting.md).

<details>
<summary>Nhật ký các đợt trước, giữ làm mốc tra cứu. Số liệu và công việc chờ ở đây thuộc các phiên bản cũ.</summary>

## HeritageQuest · tích hợp 21/12/2026

- Bắt đầu tại main / origin/main ea575ad. Không có staged hoặc Git operation dở. Giữ nguyên năm tệp unstaged sửa phục hồi Auth, sites/ untracked, stash cũ và worktree reward-handoff. Sao lưu hai patch ngoài Git, áp dụng bản vá tại 019f962 trong worktree codex/hanoi-discovery-recovery.
- Fetch xác nhận merge base ea575ad, không có PR mở. #2, 903b01d thêm 51 tệp chỉ trong tour/. Cả 51 có trên main (32 không đổi, 19 sửa, thêm 4). Nhánh Reward lệch 54/1, 2171e87 tách reward-web và bỏ panel chung. Kiểm tra giới hạn 128, entity, API và test đã có từ 808f5fe. Giữ SQL, phân quyền và RewardPanel đã tích hợp, không đưa giao diện rời vào stack.
- Node 22.23.2, npm 10.9.8, Compose 5.5.1. npm ci, audit high, build Web và Edge, contracts, Progress UI và Chrome responsive đạt trên base. Không có script lint riêng. Bundle Edge 112,05 kB gzip. Bản Internet trả HTTP 200, index-BNM7bVm9.js trùng build base. Preview SQL phục hồi 7 DB, 22 bảng, 559 dòng, không ghi vào DB chính.
- Ảnh trước ở evidence-1221 ngoài repo, / tại 1540×880, Explore > Album > .painting. Previous bên trái x975 trở về Tháp đá, Next bên phải x1185 về Khuê Văn Các. Timer 8 giây dừng ở cuối. GPS từ dca31a0 bị ẩn khi thiếu VITE_DEMO_GPS, chỉ hiện sau tham gia và có thể gửi mẫu tới check-in thật. Ưu tiên tách trình diễn và giữ nguyên kiểm thử GPS thật.

## Kết quả tích hợp trên nhánh codex/hanoi-discovery-recovery

- 019f962 giới hạn thời gian chờ SQL của Gateway, giữ lựa chọn tour sau 503. 6a07b54 thống nhất lỗi 400 với payload giả lập tại Java và Edge. Trước đó Java trả 500, Edge bỏ qua trường lạ. b61113e tách mẫu GPS và trình diễn. 9d7a7e9 sửa album và thêm kiểm thử CI. 9e1a2a0 chuyển nhãn giả lập lên trên để tránh che nút đặt tọa độ.
- Khám phá → Vào trải nghiệm → Bản đồ → Giả lập vị trí. Không cần tham gia để thử. Chọn chặng, chạm bản đồ, kéo ghim hoặc nhập tọa độ. Mũi tên dựa trên vector chiếu Leaflet, bản đồ hướng Bắc cố định. Phát tuyến qua các chặng với 1×, 2× hoặc 4× rồi Về GPS thật. Không giả lập GPS hệ điều hành. Từ chối quyền hay tải lại không giữ tọa độ giả. Dữ liệu trình diễn chỉ ở bộ nhớ trình duyệt. API từ chối trường ngoài mẫu, không thể phát hiện mọi hành vi khai báo GPS sai từ client tùy chỉnh.
- Ảnh Khuê Văn Các trong Album, 6 giây, hòa ảnh 640 ms, zoom 1,04×, tiến trình, lặp, vuốt, bàn phím, tạm dừng và reduced motion. Hết ảnh, một ảnh, lỗi ảnh và ra ngoài viewport đã thử. Phát hiện hover phát lại khi đổi icon Play, đã cố định vùng nhấn và kiểm tra hồi quy. Bộ thử dùng thứ tự do API trả để hỗ trợ điểm được thêm bởi quản trị. Đo rAF headless trong 1,5 giây chỉ phản ánh lịch callback trên máy thử. Chưa chứng minh tốc độ khung hình thiết bị thật.
- npm ci, npm audit high, tsc, build, node --check, contracts và Progress UI đạt. 103 kiểm thử Maven qua Docker gồm 15 Gateway, 23 Catalog, 17 Check-in, 34 Progress và 14 Reward. D1 local áp dụng 0001–0003 và chạy lại không còn migration. API, đăng nhập và gián đoạn SQL, Chrome Discovery, Edge browser, lịch sử điều hướng, tour, GPS, quyền, 410 điểm, 3 huy hiệu, 9 nhiệm vụ, khôi phục 503 và xuất bản chậm đạt. Chrome, Firefox và WebKit đạt 30/30 kích thước thử. Edge bundle 114,67 kB gzip so với 112,05 kB trước sửa.
- Docker local 5180 cập nhật Web và Check-in, giữ nguyên SQL, đối chiếu 559 dòng trên 22 bảng. Sau cập nhật cuối, 100 HTTP không có 503. Image cũ giữ bằng tag hq-rollback-web:20261221-1018 và hq-rollback-checkin:20261221-1018. Dùng đúng Compose hiện hành, gắn lại hai tag về heritagequest-web-web:latest và heritagequest-web-checkin:latest rồi up --no-deps --no-build --wait checkin web khi cần rollback. Không cập nhật schema production.
- Chỉ phát hành sau khi review và kiểm tra đúng SHA. GitHub chưa bật HQ_ACTIONS_ENABLED hay HQ_WORKERS_FREE. Không tự bật tính phí. API rules main trả 403, không suy đoán quy tắc. Worker công khai 88030681-5851-4b67-9fae-a4cd76e50c89 vẫn là bundle cũ index-BNM7bVm9.js. Không triển khai từ PR. Kiểm tra lại gói, quota, secrets, migration, SHA và smoke theo docs/operations.md trước và sau release.

# HeritageQuest · bàn giao 20/12/2026

## Tích hợp và phát hành giao diện hành trình

- Bắt đầu tại ea26fcf, không có staged, lưu thay đổi đăng nhập đã triển khai trong 2835ac0. Giữ nguyên stash, worktree khác và hai repo Sites. Fetch xác nhận main 49d2149, không có PR mở.
- P1 kiểm tra chọn tour khi dịch vụ gián đoạn. P2 kiểm tra phiên, API và điều hướng. P3 sửa tiêu đề bị cắt ở 320px và danh sách chọn dùng chữ quá lớn. Sau đó kiểm thử trên D1 riêng, kiểm tra Git, PR và phát hành.
- 903b01d thêm 51 tệp tour/ vào 808f5fe. Tất cả có trong main, 32 giữ nguyên, 19 thay đổi và thêm 4 tệp. 44ff37d, ba643c1, 882b244 và a6b7b6d đã cô lập demo, kiểm tra đầu vào, chỉnh UI và tích hợp Gateway. Dùng Catalog cho tiến trình POI và Tour, không chạy thêm demo. Nhánh Reward 2171e87 có giao diện rời, giữ RewardPanel tích hợp.

Bắt đầu từ main 49d2149, nhánh codex/production-sql-operations. Tour đã tích hợp. Đối chiếu 2171e87 cho thấy các thay đổi SQL của Reward đã có trong main. Dùng RewardPanel tích hợp và giữ nguyên công việc nhóm. Xem [hướng dẫn vận hành](docs/operations.md).

### Kết quả trước phát hành · e9294fe và 4f48b90

- [PASS] Tại 320 px, select gốc cắt tên sau “Quốc Tử G”. Dùng combobox có danh sách, trạng thái tải, tìm không dấu, kiểm tra kết quả trước khi thay tour và báo lỗi ngay tại danh sách. Giữ header khi cuộn, bật hiệu ứng chuyển mục theo vị trí và chờ danh mục khi vào bằng liên kết. Sửa lỗi tham chiếu nút chọn và vị trí mục Địa điểm sau reload tìm thấy trong QA.
- [PASS] npm ci trong bản sao sạch, audit 0, kiểm tra cú pháp JavaScript, TypeScript strict và kiểm tra mã không dùng, build Web và Edge. Không có cấu hình ESLint riêng. Kiểm tra cấu trúc 36 thao tác OpenAPI và 20 request Postman. Không thay mã Java sau đợt 103 test ở dưới.
- [PASS] D1 local mới, ba migration, 9 lượt ghé, 410 điểm, 3 huy hiệu, 3 chứng nhận. Kiểm tra phiên, phân quyền, điều kiện đồng thời, 429, GPS giả lập, gửi lại cùng khóa và giữ tiến độ. Docker QA dùng volume mới, qua kiểm tra Auth, danh mục, 3 tour, 9 chặng và Chrome quản trị. Ngắt SQL cho 200 → 503 AUTH_UNAVAILABLE → 200 cùng phiên. Đã dừng stack QA, giữ nguyên stack cổng 5180.
- [PASS] 10 kích thước trên Chrome, Edge, Firefox, WebKit. Điều hướng, liên kết tài khoản, đổi tour, lỗi mạng, 503, phản hồi rỗng, chống yêu cầu lặp và reload. WebKit không gửi cookie Secure qua HTTP local, kiểm tra lại bằng HTTPS. Firefox có một lượt chờ quá hạn, chạy riêng có log xác nhận các API thành công và khôi phục đúng tour. Không phải thiết bị thật.
- [PASS] Backup D1 mã hóa ngoài Git, thử khôi phục, integrity_check và foreign_key_check đạt. Không có migration chờ. Mốc rollback ngay trước bản chọn tour là d1b83d13-b5bf-4154-9b67-c010c35ca6c3.
- [BLOCKED] GitHub Actions chưa được bật vì chưa có xác nhận giới hạn chi phí. Kiểm thử bằng máy cục bộ. Xem trạng thái merge trên GitHub và phiên bản thực tế bằng wrangler deployments status. Chưa có giám sát độc lập, GPS thực địa hoặc cam kết uptime.
- [N/A] Không thay database, không có đặt chỗ, thanh toán hoặc tải file trong phạm vi phát hành này.

## Vòng rà soát tiếp theo · 20/12/2026

Ở vòng kiểm tra trước, main ở 49d2149, nhánh Tour đã tích hợp. Bản vá Worker a568775 đã chạy tại [website chính](https://hanoi.heritagequest-vn.workers.dev). GitHub chưa được push hoặc merge trong vòng này.

- Tái hiện ba lỗi trên D1 thử nghiệm. Huy hiệu chỉ phát khi đọc thành tích. Người cùng 180 điểm có hạng 1, 2, 3. Thư viện tour 102 nhận cả nội dung của tour 101. Đã chuyển cấp huy hiệu vào giao dịch thêm lượt ghé, đồng hạng bằng RANK và lọc theo tour. Kiểm thử hồi quy đạt.
- Đồng bộ mã HTTP và biên nhận check-in, GET tiến độ, ID nội dung, phân trang lịch sử và giới hạn bảng xếp hạng. Từ chối ORGANIZER gửi check-in. Phiên thành viên 30 ngày và khách 7 ngày. Kiểm tra mã phiên trước các thao tác sửa tài khoản. Đăng nhập không ghi đè phiên khách còn hoạt động.
- Từ bản sao source sạch, npm ci, audit, TypeScript, build web và edge, ba migration mới từ DB trống và kiểm thử local đều đạt. So sánh 62 tệp build trùng khớp. Đã tái hiện 429 khi hai bộ test dùng cùng hạn mức. Workflow chờ cửa sổ hạn mức mới sau khi xác minh 429 và Retry-After. Chưa chạy trên GitHub Actions.
- Chrome local mô phỏng GPS, mất biên nhận, 429 và gửi lại cùng khóa thành công. Đúng 25%, 50 điểm, mở bài đọc rồi nâng cấp khách và đăng nhập lại. HTTP local 32 yêu cầu đọc theo 4 đợt, mỗi đợt 8 yêu cầu. Tất cả trả 200, p50 242 ms, p95 292 ms. Đây là mẫu nhỏ ở máy thử.
- Docker QA riêng trên volume mới đã thử lại 503 khi ngắt SQL và phục hồi cùng phiên, CRUD, tác quyền, 3 tour, 410 điểm, 3 huy hiệu, quản trị và E2E Chrome. Đã dừng QA, giữ volume. Docker gốc tại 5180 vẫn trả 200 với 3 tour. Không cập nhật hay đổi dữ liệu ở stack gốc.
- Trước và sau migration 0003, đã xuất D1, mã hóa DPAPI, nhập vào SQLite trong bộ nhớ, kiểm tra toàn vẹn và khóa ngoại. So sánh từng dòng của cả 6 bảng không phát hiện thay đổi dữ liệu. Không dùng dump SQL trong Git. Xem [hướng dẫn](docs/operations.md).
- Đã xác minh Worker mới nhận 100% lưu lượng và không có migration chờ. HTTPS, CSP, health, danh mục, ngăn truy cập quản trị khi chưa đăng nhập, Chrome với khách và tài khoản thử cùng 40 kiểm tra giao diện đều đạt sau deploy. Chưa thử ghi điểm trên production hoặc tự động rollback bằng GitHub.

## Kiểm tra bàn giao và khả năng phục hồi

- Ngày 20/12/2026, tại commit 3017a70, đã build tuần tự với Docker Compose --no-cache trên môi trường QA. Check-in, Gateway, POI (chung mã Catalog với Tour), Progress, Reward và Web đều tạo được image. Kết quả 103 test dưới đây cũng được xác nhận trong lần build này. Sau build, kiểm tra HTTPS công khai đạt và localhost cổng 5180 trả 200. Kho Apache Snapshots cảnh báo khi tải metadata của Reward, quá trình đóng gói vẫn hoàn tất.

- Đã chạy lại Check-in 17, Gateway 15, Catalog 23, Progress 34 với JDK 21 và Reward 14 qua Maven Wrapper trong JDK 25. Tổng 103 test, 0 lỗi, 0 bỏ qua. Môi trường Windows ban đầu thiếu starter Actuator trong cache offline. Chạy Maven qua HTTPS đã bổ sung dependency. Bài giao diện Progress đạt với thử lại sau 503, lịch sử cũ và reduced motion.
- Kiểm thử với fixture trong project Docker riêng. Dừng Progress rồi khởi động lại cho kết quả SYNCED sau 4 lần. Khi mất phản hồi ở lần đầu, kết quả SYNCED sau 2 lần. Cả hai chỉ ghi một biên nhận. Các ca lease hết hạn và hết số lần thử đã đạt.
- Workflow kiểm tra API trước khi build, tách JDK theo module. Đã chạy kiểm tra cấu trúc YAML, cú pháp Bash và 20 request Postman đối chiếu với 36 thao tác trong OpenAPI của năm dịch vụ. Các link nội bộ trong tài liệu Markdown đã được kiểm tra. Chưa chạy trên hạ tầng GitHub.

## Trạng thái thực tế

| Môi trường | Kết quả |
|---|---|
| [Workers Free](https://hanoi.heritagequest-vn.workers.dev) | Đã triển khai và xác minh qua HTTPS. Worker hanoi, D1 heritagequest-hanoi, React và tài nguyên tĩnh. Phiên bản đã kiểm chứng ở vòng trước 2dcc6efe-d148-4e1c-80d1-1e5ef9f9abb1. Phiên bản trước 3cc00ce1-2e7c-4832-a931-ed935017b539. Khách đã giữ phiên và tour-102 qua lần redeploy đầu tiên. |
| Docker 5 dịch vụ + Gateway Auth | Build và thử trên máy, cấu hình HTTPS qua Caddy và SQL Server Express đã chạy ở môi trường cô lập. Chưa vận hành cụm Java trên máy chủ Internet. |
| [Sites v2](https://heritagequest-hanoi.hiro-hazakur-5097.chatgpt.site) | Demo riêng ở repo Sites, ba58feb. Đã xác minh khách giữ tour sau cập nhật. |

## Các vòng khắc phục và kiểm chứng

- SQL Server giữ giao dịch và dữ liệu hiện có. Tách seed, chuẩn hóa bảng Reward, bỏ quyền DDL thường trực, thêm chỉ mục và ghép lại SQL user khi restore. Cấu hình kết nối và health đi qua các DB thật.
- Docker build đã chạy 103 test Java, gồm Catalog 23, Gateway 15, Check-in 17, Progress 34 và Reward 14. Luồng xuyên dịch vụ, CRUD, phân quyền, trùng lặp, giao nhận thưởng, xuất bản chậm, cập nhật đồng thời và E2E Chrome đạt. Thử ngắt SQL trên QA cho kết quả 200 → 503 AUTH_UNAVAILABLE → 200 sau khôi phục. Lỗi do mất kết nối vẫn phải trả trạng thái dịch vụ không khả dụng.
- HTTPS thử trên catalog trống đã tạo được POI và tour rồi tham gia, mở khóa, hoàn thành 100% và nhận 42 điểm. Đã kiểm tra lại sau khi khởi động lại SQL và build web. Sáu backup COPY_ONLY có checksum, restore trên volume mới và CHECKDB đạt. Init chạy lại thành công và dữ liệu phục hồi có 42 điểm.
- Vite 6.4.6, TypeScript và production build đạt. npm audit ở web và edge đều báo 0. Wrangler local đã thử D1, 9 check-in, ba tour, 410 điểm, 3 huy hiệu, GPS, replay đồng thời, phiên, mật khẩu, thu hồi quyền, khóa xuất bản, kiểm tra chủ sở hữu và integrity_check. Cần khởi động lại Wrangler dev sau khi thay dist.
- URL Workers trả 200 cho trang chủ, health, explore với 9 địa điểm và 3 tour. API yêu cầu danh tính trả 401 khi thiếu phiên. Khách gọi quản trị và ghi khác nguồn trả 403. Chrome trên URL công khai đã tham gia, tải lại, chuyển từ khách sang tài khoản thử, đăng xuất và đăng nhập giữ tour. D1 export nhập lại vào SQLite đạt integrity_check, không có lỗi khóa ngoại. Không ghi điểm thử lên bảng xếp hạng công khai.
- Trên URL Workers và Sites, Chrome, Edge, Firefox, WebKit đều qua 320, 375, 390, 414, 768, 1024, 1366, 1440, 1920 và ngang 844×390. Kiểm tra trang chủ, modal, tìm kiếm, đăng nhập, tràn chiều ngang và thao tác chạm giả lập. Chưa thử trên điện thoại thật, GPS tại di tích hoặc Safari iOS thực tế.

## Tiếp tục theo thứ tự ưu tiên

1. Bảo quản khóa ký và pepper trong kho khóa độc lập và sao lưu D1 định kỳ. Chưa kiểm chứng khôi phục thảm họa toàn bộ Worker trên tài khoản mới. Tài khoản quản trị cần xác minh thủ công. Dữ liệu QA chỉ gồm danh tính tổng hợp và tour thử.
2. Duyệt workflow, cấp token CI tối thiểu qua GitHub environment và kiểm tra ngân sách Actions trước khi bật. YAML đã parse, chưa có lượt chạy GitHub hay rollback sự cố thật. PR preview chỉ chạy trong runner.
3. Theo dõi quota, đo độ trễ tại Việt Nam, tải đồng thời, kiểm tra thiết bị thật và cài cảnh báo nếu có dịch vụ miễn phí phù hợp. Không cam kết uptime 24/7. Không đồng bộ DB giữa ba bản. Chưa xác minh toàn bộ API nội bộ Java tương đương trên Worker.

</details>
