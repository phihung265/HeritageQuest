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
