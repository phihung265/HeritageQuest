# Đối chiếu yêu cầu và kế hoạch kiểm thử

## Kiểm tra chọn tour và điều hướng

Chạy sau bước tạo D1 **local** trong [hướng dẫn vận hành](operations.md). Từ edge, khởi động `npx --no-install wrangler dev --local --local-protocol https --ip 127.0.0.1 --port 18771`. Từ thư mục gốc, đặt NODE_PATH tới Playwright như hướng dẫn bên dưới, cài các trình duyệt tương ứng rồi chạy trong PowerShell.

```powershell
$env:HQ_LOCAL_HTTPS="true"
node scripts/test-navigation.cjs chrome msedge firefox webkit
```

Chỉ chấp nhận chứng chỉ tự ký cho địa chỉ loopback cố định của QA. Với WebKit phải dùng HTTPS để gửi cookie Secure khi tải lại. CI dùng Chrome và HTTP loopback. Nếu vừa chạy bài giới hạn đăng nhập, đợi hết cửa sổ một phút. Mỗi trình duyệt kiểm tra 10 kích thước, Back, Forward, reload, menu, bàn phím, reduced motion, liên kết tài khoản và giữ nguyên hành trình khi offline, lỗi 503 hoặc không có chặng. Chỉ giả lập lỗi mạng trong trình duyệt QA. Đặt HQ_SHOTS tới thư mục có sẵn ngoài Git để lưu ảnh Chrome nếu cần.

## Phạm vi môn học

Nhóm đối chiếu với phân công của năm thành viên, [đặc tả chức năng](requirements.md) và [hợp đồng API](API_CONTRACT_V1.md). Chưa có thang điểm chính thức trong kho mã. Dùng [kịch bản bảo vệ](defense.md) để tái hiện bằng chứng trên Docker.

## Phạm vi bàn giao

Mỗi thành viên phụ trách một trong năm dịch vụ nghiệp vụ. API Gateway là hạ tầng dùng chung, tích hợp Auth. Bản web chạy năm dịch vụ Java nghiệp vụ cùng một tiến trình Java cho Gateway, một web server và một SQL Server.

| Phụ trách theo phân công | Phần đã có và đã bổ sung | Bằng chứng |
|---|---|---|
| Kim Hải Long | POI, tọa độ, khu vực check-in, bài đọc, ảnh đại diện, quản lý và ẩn điểm | [Mã POI](../poi/src/main/java/vn/hq/poi), [dữ liệu](catalog.md), [giao diện](../web/src/PoiEditor.tsx), T02–T03 |
| Nguyễn Quang Huy | Tour, nhiệm vụ có thứ tự, bản nháp, phát hành, tham gia và xác minh | [Mã Tour](../tour/src/main/java/vn/hq/tour), [giao diện](../web/src/TourEditor.tsx), T04–T06 |
| Hoàng Nguyễn Phi Hùng | Check-in và hạ tầng Gateway tích hợp Auth, JWT, bảy điều kiện check-in, Haversine, bản đồ, chống ghi trùng và thử lại | [Gateway](../gateway), [Check-in](../checkin), [web](../web/src/main.tsx), T01, T06–T08, T11, T21–T25 |
| Đào Danh Huy | Tiến độ, phần trăm, thư viện bài đọc, lịch sử và hàng đợi thưởng | [Progress](../progress), T05, T09–T11 |
| Hoàng Tùng Lâm | Giao dịch, điểm, ba huy hiệu, quản trị và xếp hạng theo tour | [Reward](../reward-service), [giao diện](../web/src/RewardPanel.tsx), T09–T12 |

POI và Tour có hai dự án Maven, hai bộ test và hai Dockerfile riêng. Mỗi container có cấu hình và database riêng. Tour-101 và tour-102 là hai tuyến chính có 4 và 3 chặng. Tour-103 là tuyến bổ sung 2 chặng, giữ cho dữ liệu cũ. Bốn điểm Văn Miếu có tham chiếu bản đồ. Chưa có biên bản đo GPS ngoài thực địa.

## Tài liệu chung

- [Tổng quan, SRS, quy trình nghiệp vụ, sơ đồ ca sử dụng và hoạt động](requirements.md)
- [Sơ đồ trình tự, kiến trúc SOA, thành phần và triển khai](architecture.md)
- [ERD của từng dịch vụ](data-model.md)
- [Cài đặt và sử dụng theo vai trò, năm OpenAPI và Postman](guide.md)
- [Slide báo cáo nhóm](HeritageQuest.pptx) và [kịch bản demo](demo.md)

## Kế hoạch

**Mục tiêu** là kiểm chứng hành trình xuyên năm dịch vụ, quyền truy cập và khả năng phục hồi sau lỗi. Chạy test Java trong từng module khi build Docker, sau đó kiểm thử qua API trên SQL Server và thao tác trên trình duyệt. Dùng PowerShell 7, Docker Compose, dữ liệu mẫu nguyên trạng và tài khoản mới cho từng ca. Tách hai môi trường thử với dịch vụ thật và dịch vụ giả lập. Không dùng lệnh ngắt dịch vụ trên bản demo chung.

**Điều kiện đạt** gồm build thành công, không có test Java thất bại, không lộ bài đọc, không ghi trùng khi thử lại, tiến độ và điểm khớp dữ liệu mẫu. Khi lỗi, ghi lại mã HTTP, mã lỗi nghiệp vụ và mã check-in, đối chiếu log dịch vụ liên quan, sửa và chạy lại ca cùng các ca liên quan. Không ghi JWT vào báo cáo.

### Bộ thử tích hợp riêng

Chạy bên dưới từ gốc repo. Mỗi lần chạy tạo dữ liệu thật trong project thử của Docker. Dùng tên project và cổng chưa dùng. Nếu đổi tên, thay tham số tương ứng khi xuất OpenAPI.

```powershell
./scripts/setup.ps1
$env:HQ_WEB_PORT='15183'
$stack=@('compose','-p','hq-course-test','-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml','-f','compose.local-login.yaml','-f','compose.docs.yaml')
docker @stack up -d --build
docker @stack ps -a
docker @stack logs --tail 10 gateway poi tour checkin progress reward-service
```

Chờ các dịch vụ và Gateway báo Started. Với `compose.deploy.yaml`, Web chờ tối đa 90 giây để các cổng API mở trước khi khởi động Nginx, kể cả khi Docker Desktop tự khởi động lại. Nếu một dịch vụ vẫn chưa sẵn sàng sau thời hạn này, Web ghi cảnh báo và phục vụ các chức năng còn khả dụng. Kiểm tra log và API trước khi chạy thử. Trong cùng cửa sổ PowerShell, chạy

```powershell
$base='http://127.0.0.1:15183'
./scripts/test-progress.ps1 -BaseUrl $base
./scripts/test-poi-management.ps1 -BaseUrl $base
./scripts/test-authoring.ps1 -BaseUrl $base
./scripts/test-publish-delay.ps1 -Project hq-course-test
./scripts/test-journey.ps1 -BaseUrl $base
./scripts/test-auth-recovery.ps1 -Project hq-course-test
./scripts/export-openapi.ps1 -Project hq-course-test
./scripts/test-reward-handoff.ps1 -Web -Project hq-course-test -Recovery
./scripts/test-independence.ps1 -Project hq-course-test
```

Bài thử `test-publish-delay.ps1` lần lượt giữ khóa trên bảng POI và Progress 6 giây, sau đó giữ khóa 3 giây cho từng ca đọc tiến độ đã lưu của usr-888 và xác minh check-in mới. Chỉ dùng project thử có tên dạng `hq-…-test` và không chạy đồng thời với các bài thử khác.

`test-auth-recovery.ps1` chỉ chạy trên project thử có volume riêng. Trong lúc kiểm tra, script tạm dừng SQL Server của project đó, kiểm tra mã `503 AUTH_UNAVAILABLE`, khôi phục SQL trong khối `finally` và dùng lại cùng JWT. Chạy riêng bài thử này để không gián đoạn các bài khác.

Bài bàn giao điểm dừng và khởi động Reward trong project thử. Progress kiểm tra mỗi 5 giây, gửi lại sau một phút nếu lần đầu lỗi. Nếu mất phản hồi sau khi ghi, lần gửi tiếp theo vẫn giữ khóa cũ và phải đợi thêm 5 phút. Lệnh cuối kiểm tra quyền SQL rồi lần lượt ngắt và khởi động từng dịch vụ nghiệp vụ. Sau khi chạy xong cả phần giao diện bên dưới, chạy `docker @stack down` rồi `Remove-Item Env:HQ_WEB_PORT` nếu đã đặt biến cho riêng cửa sổ này. Lệnh down giữ volume. Các ca mất phản hồi và hết lượt dùng [cấu hình giả lập riêng](../README.md).

### Kiểm thử giao diện

Cần Node.js, Chrome, PowerShell 7 và Playwright. Dùng project thử đã sẵn sàng với đăng nhập khách và GPS do Playwright cung cấp. Script tạo tài khoản dùng một lần, một POI, một tour và một huy hiệu tắt. Chạy từ thư mục gốc và giữ nguyên ba huy hiệu mẫu.

```powershell
$qa=Join-Path $env:TEMP 'heritagequest-browser'
npm install --prefix $qa --no-audit --no-fund playwright@1.62.1
$env:NODE_PATH=Join-Path $qa 'node_modules'
node scripts/test-auth.cjs hq-course-test
node scripts/test-explore.cjs hq-course-test
node scripts/test-progress-ui.cjs
node scripts/test-web.cjs http://127.0.0.1:15183 hq-course-test
```

## Ca kiểm thử tích lũy đến ngày 21/12/2026

| Mã | Yêu cầu | Dữ liệu và thao tác | Kết quả quan sát |
|---|---|---|---|
| T01 | F05, F08 | test-gateway qua test-progress, bỏ JWT, JWT sai, ORGANIZER và header giả | 401, 401, 403. Khách hợp lệ ghi vào đúng tài khoản. |
| T02 | F01 | test-poi-management, nhập Unicode, tọa độ sai, trùng mã, sửa chéo và bản cũ | Lưu được Unicode, từ chối đầu vào sai, 403 khi sửa chéo, 409 khi xung đột. |
| T03 | F01–F02 | test-authoring, tạo POI với ảnh và bài đọc, ẩn rồi hiện lại | Khách thấy ảnh, bài đọc khóa trả 403, điểm ẩn trả 404 và biến mất khỏi danh sách. |
| T04 | F03 | test-authoring, xóa nháp, lưu chặng trùng, sửa sai chủ, đổi thứ tự và gửi bản cũ | Nháp xóa rời danh sách, từ chối 422, 403, 409 tương ứng. Giữ đúng thứ tự mới. |
| T05 | F03–F04, F06 | Xuất bản khi POI bị ẩn, sau đó khôi phục rồi thử lại | Lần đầu 422. Tour mới chạy đủ 0%, 50%, 100%, hai bài đọc và 25 điểm. |
| T06 | F04–F05 | test-journey, chưa tham gia, tham gia hai lần, bỏ chặng, GPS ngoài vùng | 403, ghi danh một lần, 422 sai thứ tự và 422 ngoài vùng. |
| T07 | F05 | test_checkin.py, hai yêu cầu đồng thời, thay payload, phát lại lỗi | Cùng biên nhận 201, 409 khi đổi dữ liệu, lỗi 422 phát lại nguyên trạng. |
| T08 | F05–F06 | test-recovery và tùy chọn -LostReply, test-progress-lease | Ba lần ngắt Progress đồng bộ sau 4, 3 và 3 lượt thử. Mất phản hồi đồng bộ sau 2 lượt. Mỗi ca chỉ có một biên nhận. Hết lượt chuyển REVIEW. |
| T09 | F02, F06–F07 | test-journey, lần lượt đi hết ba tour và phát lại từng check-in | 9 chặng, 12 lượt mở khóa, điểm tích lũy 180, 320, 410 và 3 huy hiệu. Tài khoản khác không đọc được. |
| T10 | F06–F07 | test-reward-handoff -Recovery | Có REWARD_FAILED khi Reward dừng, sau đó REWARD_GRANTED và đúng 50 điểm. |
| T11 | F01–F07 | Newman chạy bộ tích hợp với khách mới và bộ Check-in trên môi trường giả lập riêng | Bản tích hợp đạt 23 điều kiện trong 20 yêu cầu, tour một chặng nhận 42 điểm. Bản giả lập đạt 23 điều kiện trong 12 yêu cầu. |
| T12 | F03–F06, F08 | Chrome tự động, khung nhìn 390 × 844 và 1366 × 850, thử localhost và 127.0.0.1 | Khách xem ảnh, check-in, thấy 25% và thư viện. ADMIN tạo, ẩn, hiện lại POI, đổi thứ tự, xuất bản, chọn tour mới và tạo huy hiệu tắt. Không tràn ngang trong các bước thử. |
| T13 | F03–F04, F06 | test-publish-delay, làm chậm POI rồi Progress 6 giây | Mỗi lần gọi xuất bản trả 200, một lần đổi trạng thái, đúng hai quy tắc khác nhau. |
| T14 | F03–F04 | test-authoring, danh sách nhiệm vụ và tour đã tham gia | Ẩn nháp, giữ thứ tự, chỉ hiện đúng thành viên. |
| T15 | F03–F04, F06 | Gửi định nghĩa một chặng, gửi số chặng khác qua API cũ, sau đó gửi lại định nghĩa | Lần lượt trả 200, 409 VERSIONED_DEFINITION, 200. Tour chưa có phiên bản vẫn nhận số chặng. |
| T16 | F03–F04 | Tour kiểm tra bản nháp có địa điểm trùng và xung đột phiên bản | Lệnh lưu nháp từ chối POI lặp, sửa bằng phiên bản cũ trả 409. Không thay đổi tour đã công bố. |
| T17 | F04–F06 | Đọc tour khi Progress chậm 3 giây | Tour trả 200, giữ đúng thành viên, phần trăm và mã các chặng đã hoàn thành. |
| T18 | F01, F03, F05 | Chrome nhận phản hồi check-in hỏng, mất phản hồi xuất bản, sửa POI cùng lúc | Check-in gửi lại cùng khóa và nội dung. Tour xuất hiện sau một lần POST. Bản nhập POI được giữ khi chuyển tour và phiên bản cũ bị từ chối. |
| T19 | F05–F06 | Xác minh check-in khi đọc Progress chậm hơn 1,5 giây | Lần đầu trả 201, gửi lại cùng khóa trả nguyên phản hồi và mã check-in. |
| T20 | F05–F07 | Chrome chọn GPS ngoài vùng, sau đó vào vùng và kiểm tra phần thưởng | Giữ tiến độ 0% khi bị từ chối, sau khi thành công hiển thị 50 điểm, bảng xếp hạng và lịch sử. |
| T21 | F00 | test-auth, cookie luân chuyển, nâng cấp khách, đổi mật khẩu và đổi vai trò | Từ chối nâng quyền khi đăng ký, không chuyển được phiên của khách khác. Thu hồi phiên cũ khi đổi mật khẩu hoặc đổi vai trò. |
| T22 | F00 | Chrome tải lại sau check-in, đăng ký khách, cập nhật tên, đổi mật khẩu, đăng nhập lại, gia hạn | Giữ đúng tiến độ 25%, 50 điểm, tên và bài đọc. Admin đăng nhập bằng email. |
| T23 | F00 | Tạo phiên bằng bản Auth cũ trên dữ liệu thử, tắt tiến trình cũ và chuyển sang Gateway | JWT cũ vẫn truy cập được. Cookie cũ gia hạn đúng người dùng và mã phiên. Đăng xuất thu hồi JWT. |
| T24 | F00 | test-explore trên Chrome, tải lại sau 503, đổi hành trình và quay lại bằng phiên khách | Hiển thị lại địa điểm và tour, điều hướng đúng hành trình đã chọn. |
| T25 | F00 | test-auth-recovery, tạm dừng SQL Server trong project riêng và thử lại cùng JWT | Đọc POI trả 200 trước khi dừng, 503 AUTH_UNAVAILABLE khi không thể xác minh phiên, rồi 200 sau khi SQL tiếp tục hoạt động. |
| T26 | F00–F08 | test-independence trên project thử riêng | Sáu tài khoản SQL chỉ truy cập đúng DB của mình. Mỗi lần dừng một dịch vụ, bốn đường dẫn kiểm tra khác vẫn hoạt động. Khi khởi động lại, kiểm tra cả năm. |
| T27 | F02, F04, F06, F07 | [test-authoring](../scripts/test-authoring.ps1) cho một khách hoàn thành hai tour cùng điểm. [Worker](../edge/test.mjs) còn thử hai lượt cùng thời điểm. | Docker cộng 25 + 12 điểm. Một bài đọc thuộc tour đầu tiên kể cả khi lọc. Hai chứng nhận trong ca Worker vẫn riêng biệt. |
| T28 | F06 | [test-web](../scripts/test-web.cjs) trả 503 một lần khi mở lịch sử, bấm Thử lại | Gửi lại đúng URL chứa tour và số trang, nhận 200 và hiện hoạt động. |
| T29 | F00, F03, F08 | test-web sao chép tour đã xuất bản, sửa tên và điểm, cập nhật hồ sơ trước khi lưu | Tên, thứ tự và điểm còn nguyên khi lưu bản sao. Xóa bản nháp vẫn mở được bản gốc với số điểm cũ. |
| T30 | F07, F08 | edge/test.mjs sửa ngưỡng huy hiệu đếm chặng | Nhận 2 147 483 647, từ chối số kế tiếp bằng 422. Huy hiệu hoàn thành tour vẫn yêu cầu ngưỡng 1. |
| T31 | F00, F05–F07 | [test-edge-browser](../scripts/test-edge-browser.cjs) trên Worker cục bộ. Giả lập 503 khi kiểm tra phiên và đăng nhập. Làm mất biên nhận check-in rồi trả 503, 429 trong trình duyệt. | Khi chưa rõ trạng thái phiên, chọn Thử lại. Phiên hợp lệ trở về đúng hành trình mà không tạo khách hoặc đăng nhập lần hai. Nếu không có phiên, đăng nhập lại được. Gửi lại check-in giữ nguyên khóa và nội dung, đạt 25%, 50 điểm và mở một bài đọc. |

**Sau khi tách dịch vụ**, nhóm chạy 106 ca Java gồm POI (9), Tour (16), Check-in (17), Progress (35), Reward (14) và Gateway có Auth (15). Các ca tích hợp và giao diện được ghi riêng. Bộ kiểm thử của bản Tour thực hành trước đây thuộc phiên bản cũ, xem lịch sử tại `e29b43c:tour`.

## Kiểm chứng bổ sung trên Workers, D1 thử và fixture

Chạy `node scripts/check-contracts.cjs` để kiểm tra 38 thao tác được mô tả trong 5 file OpenAPI và đối chiếu đường dẫn, phương thức của 20 request trong collection tích hợp. Kết quả này không thay thế việc chạy API. Các số liệu bên dưới lấy từ những ca kiểm thử độc lập. Kết quả trên URL công khai thuộc bản đã phát hành, không chứng minh nhánh mới đã lên Internet.

| Phạm vi | Cách tái hiện | Đã quan sát |
|---|---|---|
| F00, F04 | `node scripts/test-edge-browser.cjs https://hanoi.heritagequest-vn.workers.dev` với Chrome và tài khoản thử | Khách tham gia tour, tải lại, đăng ký, đăng xuất và đăng nhập vẫn giữ tour. Script tạo tài khoản thử, chỉ chạy trong đợt nghiệm thu đã được phép. |
| F01–F03, F08 | `npm test --prefix edge` trên Wrangler local với D1 thử | Không sửa được điểm của người khác, từ chối revision cũ, khóa tour đã xuất bản, chặn ORGANIZER check-in và chặn thay đổi cấu hình huy hiệu sai vai trò. |
| F05–F07 | Cùng bộ API local, 3 tour, 9 chặng | Từ chối sai thứ tự, ngoài vùng, sai số quá mức, mẫu hết hạn và mã lượt sai. Gửi song song trả cùng biên nhận. Đủ 410 điểm, 3 huy hiệu, 3 chứng nhận. Bằng điểm thì cùng hạng. Lọc bài đọc theo tour và phân trang lịch sử đúng. |
| Khả năng phục hồi | `node scripts/test-edge-browser.cjs` trên localhost sau khi đợi cửa sổ giới hạn mới | Mô phỏng GPS và mất phản hồi sau commit rồi trả 429. Gửi lại giữ nguyên nội dung và khóa, hoàn thành 25%, tổng 50 điểm. |
| F05, F06 | `test-recovery.ps1` với fixture tách biệt, thêm `-LostReply` cho ca thứ hai, sau đó chạy `test-progress-lease.ps1` | Giữ Progress dừng đến khi Check-in nhận việc lần thứ hai. Bộ đếm `tries` tăng khi nhận việc, trước lúc gọi HTTP. Ba lần chạy sau deploy ngày 21/12 đồng bộ sau 4, 3 và 3 lượt. Ca mất phản hồi cần 2 lượt. Mỗi ca có một biên nhận. Worker không vượt hạn gửi khi lease cũ hết hiệu lực. |
| Giao diện | `scripts/test-responsive.cjs` với Chrome, Edge, Firefox, WebKit | 40/40 cấu hình viewport trên URL Workers đạt. Chưa kiểm tra trên thiết bị vật lý. |
| Production | `node edge/smoke.mjs` | HTTPS, CSP, health, danh mục và bảo vệ API quản trị đạt. Không ghi điểm công khai. |

Địa chỉ, giới hạn, cách tạo DB thử và phục hồi trong [hướng dẫn vận hành](operations.md).

## Trước buổi báo cáo

- Đối chiếu đề hoặc mẫu nộp của giảng viên nếu nhóm nhận được. Xác nhận hạn nộp và người duyệt PR. Nhóm cần thống nhất các API mở rộng trong [hướng dẫn](catalog.md).
- Tập lần một với tài khoản khách mới và một bản nháp do người tổ chức tạo. Tập lần hai với kịch bản ngoài vùng, gửi lại và giải thích cách phục hồi. Chưa xác nhận nhóm đã tập đủ hai lần.
- Kiểm tra thiết bị thật, quyền vị trí, mạng tải bản đồ và kết nối máy chiếu. Các ca GPS giả lập không thay thế việc đo tại di tích. Chưa kiểm thử tải lớn. [Website chính](https://hanoi.heritagequest-vn.workers.dev) chạy trên Workers và D1 riêng. Sites là bản demo dự phòng. Khi trình bày kiến trúc năm dịch vụ, dùng bản Docker chạy Java và SQL Server.

### Bản đồ và album

Chạy trên môi trường thử. Dùng node scripts/test-discovery.cjs với Worker cục bộ ở 18771 để kiểm tra bản đồ không ghi dữ liệu, sau đó check-in giả lập đủ bốn chặng không cần GPS và kiểm tra 180 điểm, huy hiệu cùng bốn bài đọc sau khi tải lại. Với Docker tách riêng ở 18772, dùng node scripts/test-discovery.cjs http://127.0.0.1:18772 cho bản đồ. Chạy node scripts/test-location.cjs $project với project Docker QA để kiểm tra hai chặng bằng nút Giả lập vị trí, mất phản hồi, gửi lại, mở bài và phục hồi tiến độ. Nút này gửi tọa độ mẫu theo hợp đồng GPS trên cả Docker và web. Các kiểm tra từ chối trường source=demo trong test-gateway.ps1 và edge/test.mjs vẫn áp dụng. GPS trình duyệt chưa có chứng thực phần cứng.

Hoàn thành chặng cuối bằng GPS hoặc vị trí giả lập. Kiểm tra cửa sổ hoàn thành chỉ hiện ở 100%, số chặng và điểm đúng theo tour. Kiểm tra hai nút chuyển tới Thành tích và danh sách hành trình. Tải lại hoặc mở tour đã hoàn thành không làm hiện lại cửa sổ.

Tại trang Khám phá, hình bên cạnh tiêu đề chạy mỗi 6 giây, hòa ảnh 640 ms. Vuốt trái hoặc dùng mũi tên phải để xem điểm tiếp theo. Chọn ngược lại để xem điểm trước. Rê chuột hoặc ẩn tab để thử tạm dừng. Khi chuyển focus vào ảnh hay chọn thủ công, bấm Phát để tiếp tục. Reduced motion mặc định không phát.
