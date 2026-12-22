# Cài đặt, sử dụng và tra cứu API

## Dùng ngay trên trình duyệt

Mở [HeritageQuest Hà Nội](https://hanoi.heritagequest-vn.workers.dev). Bạn có thể xem bản đồ và các tuyến trước khi đăng nhập. Chọn **Vào trải nghiệm** rồi **Tham gia hành trình**. Ở chặng đầu tiên, chọn **Giả lập vị trí** hoặc cấp quyền GPS và chọn **Lấy vị trí**, rồi **Check-in**. Nếu bị gián đoạn sau khi gửi, chọn **Gửi lại** để giữ mã lượt cũ. Khi bị giới hạn thao tác, đợi một phút.

Khi máy chủ xác nhận chặng cuối, cửa sổ **Hoàn thành hành trình!** hiện một lần. Điểm trong cửa sổ tính theo tour vừa đi. Huy hiệu thuộc sổ của người chơi. Chọn **Xem thành tích** để kiểm tra tổng điểm hoặc **Khám phá tour khác** để xem danh sách hành trình. Bấm Esc hoặc dấu × để đọc tiếp.

Để giữ tiến độ trên thiết bị khác, chọn **Khách → Đăng ký và giữ tiến độ** trước khi đăng xuất. Tài khoản này chỉ dùng trên website Workers. Docker và Sites có kho dữ liệu riêng. Tọa độ mẫu không chứng minh người chơi đã tới di tích.

## Cài bản tích hợp

Dùng Docker Desktop chạy Linux containers, Docker Compose từ 2.24.4 và PowerShell 7. Máy cần tải được image SQL Server 2022 và các gói Maven, npm khi build lần đầu. Tại thư mục gốc, chạy

```powershell
./scripts/deploy-web.ps1
```

Lệnh tạo các khóa còn thiếu trong `.env`, khởi tạo các database dịch vụ, bao gồm HQ_Auth, build web và các dịch vụ, rồi thử phản hồi qua Gateway. Chờ dòng `HeritageQuest is ready`. Mở [web cục bộ](http://localhost:5180). Xem [README](../README.md) nếu cần đổi cổng hoặc triển khai HTTPS.

Nếu thấy 503 ngay sau khi khởi động, xem trạng thái và log bằng các lệnh dưới đây. Hai container khởi tạo `db-init` và `progress-init` kết thúc với mã 0 là bình thường. Sau khi sửa cấu hình, chạy lại lệnh triển khai. Giữ nguyên volume và file `.env` để bảo toàn dữ liệu.

```powershell
docker ps -a --filter name=heritagequest-web
docker logs --tail 40 heritagequest-web-gateway-1
docker logs --tail 40 heritagequest-web-progress-1
docker logs --tail 40 heritagequest-web-tour-1
```

## Đăng nhập theo vai trò

Chọn **Đăng nhập** để đăng ký hoặc truy cập tài khoản. **Vào trải nghiệm** tạo phiên khách. Chọn **Khách → Đăng ký và giữ tiến độ** để tiếp tục trên thiết bị khác. Vào **Hồ sơ** để cập nhật tên, đổi mật khẩu hoặc đăng xuất. Xem [mô-đun Auth của Gateway](auth.md) để cấp quyền người tổ chức và quản trị.

### Du khách

1. Trên trang **Khám phá**, chọn một trong ba hành trình nổi bật hoặc một điểm trên bản đồ. Chọn **Vào trải nghiệm** để mở tour đó. Sau khi đăng nhập, dùng danh sách **Hành trình của bạn** để đổi tour và đọc mô tả từng chặng. Chọn **Tham gia hành trình**. Trên bản đồ, vòng tròn biểu thị vùng được phép check-in.
2. Dùng **Lấy vị trí** để lấy GPS thiết bị hoặc **Giả lập vị trí** để chọn tâm chặng hiện tại. Chọn **Check-in** để lưu tiến độ, mở bài đọc, tính điểm xếp hạng và xét huy hiệu theo cùng quy tắc. Các lượt tập cũ chưa gửi lên máy chủ không được cộng hồi tố. Dùng **Thử trên bản đồ** khi chỉ muốn kéo ghim và phát tuyến.
3. Khi nhận phản hồi, đợi thanh tiến độ thay đổi. Nếu mất kết nối, dùng **Gửi lại** để giữ nguyên khóa. Dùng **Cập nhật** nếu tiến độ chưa kịp đồng bộ.
4. Mở **Thư viện** để đọc lại bài. Trong **Phần thưởng**, xem thành tích, lịch sử tour và bảng xếp hạng. Điểm có thể xuất hiện sau bài đọc.

### Người tổ chức

1. Vào **Quản lý điểm**, chọn **Thêm điểm**, nhập mã duy nhất, tên, mô tả, tọa độ và bán kính. Có thể nhập ảnh HTTPS hoặc `/images/poi-001.jpg`. Thêm bài đọc rồi lưu.
2. Để ẩn hoặc hiện lại, chọn điểm của mình, thay đổi ô **Ẩn điểm với du khách** và lưu. Trạng thái **Tạm đóng** vẫn cho phép xem mô tả. Cả hai lựa chọn đều chặn check-in. Tránh ẩn điểm đang phục vụ tour trong lúc trình diễn.
3. Vào **Quản lý tour**, đặt tên, thêm chặng và điểm thưởng. Nút **Lên**, **Xuống** và **Bỏ chặng** thay đổi danh sách. Chọn **Lưu bản nháp**. Có thể tiếp tục sửa hoặc xóa bản nháp.
4. Chọn **Xuất bản** rồi xác nhận. Nếu một điểm đã ẩn, hiện lại hoặc bỏ khỏi bản nháp trước khi xuất bản. Nếu có xung đột phiên bản, tải lại rồi nhập lại thay đổi. Tour đã công khai có thể sao chép để tạo tuyến khác.
5. Đổi sang tài khoản du khách để thử tour mới. Người tổ chức chỉ quản lý các bản ghi của mình.

### Quản trị viên

ADMIN có thể thao tác với điểm và bản nháp của mọi chủ sở hữu. Mở **Phần thưởng** và chọn **Quản lý huy hiệu**. Nhập mã, tên, mô tả, quy tắc và ngưỡng. Dùng tài khoản du khách mới để kiểm tra kết quả. Giữ nguyên ba huy hiệu mẫu khi chạy bộ nghiệm thu.

## OpenAPI và Postman

Năm tệp OpenAPI dưới đây tương ứng năm dịch vụ nghiệp vụ. Gateway xử lý trực tiếp [danh mục công khai](catalog.md#xem-trước-trên-trang-chủ) và tài khoản.

Các API [xác thực](auth.md) sử dụng cookie phiên. Với API nghiệp vụ dưới `/api/v1`, gửi JWT qua `Authorization: Bearer <token>`. Gateway tự điền danh tính. Các đường dẫn `/internal/v1` chỉ dùng trong mạng Compose. Tài liệu gốc là [hợp đồng v1](API_CONTRACT_V1.md). Xem thêm [các quyết định tích hợp](contract-issues.md) và [thao tác xuất bản](catalog.md).

| Dịch vụ | OpenAPI | Nội dung |
|---|---|---|
| POI Content | [poi.json](openapi/poi.json) | Điểm, ảnh, bài đọc, geofence |
| Tour & Quest | [tour.json](openapi/tour.json) | Bản nháp, nhiệm vụ, tham gia, xác minh |
| Check-in | [checkin.json](openapi/checkin.json) | POST verify với Idempotency-Key UUID v4 |
| Progress | [progress.json](openapi/progress.json) | Lịch sử, mở khóa, tiến độ, quy tắc, hàng đợi |
| Reward | [reward-service.json](openapi/reward-service.json) | Cấp thưởng, huy hiệu, xếp hạng |

Nhập trực tiếp JSON vào Postman để xem từng dịch vụ. Để xem Swagger UI cục bộ, chạy ví dụ sau từ gốc repo rồi mở [Swagger UI](http://localhost:5188). Thay poi.json bằng tên file tương ứng. Dừng bằng Ctrl+C. Cổng này phục vụ tài liệu. Dùng collection qua cổng web để kiểm tra API có JWT.

```powershell
docker run --rm -p 127.0.0.1:5188:8080 -v "${PWD}/docs/openapi:/specs:ro" -e SWAGGER_JSON=/specs/poi.json swaggerapi/swagger-ui
```

Để tạo lại các JSON, dùng stack riêng ở [kế hoạch kiểm thử](acceptance.md) kèm compose.docs.yaml. Cấu hình đó bật tài liệu Reward trong mạng riêng mà không công bố cổng nội bộ. Khi dịch vụ sẵn sàng, chạy `./scripts/export-openapi.ps1 -Project hq-course-test`. Bản xuất bổ sung máy chủ cục bộ và cách xác thực qua Gateway.

### Chạy collection tích hợp

1. Dùng database thử. Nhập [HeritageQuest Integrated](../postman/HeritageQuest-Integrated.postman_collection.json). Đặt biến môi trường Postman `baseUrl` theo cổng thử, chẳng hạn `http://127.0.0.1:15183/api/v1`.
2. Tạo JWT ORGANIZER cho `organizerJWT` và JWT TOURIST mới cho `touristJWT`. Lưu hai giá trị trong môi trường cục bộ. Mỗi lần chạy dùng UserId khách mới để so sánh số điểm chính xác.
3. Dùng Collection Runner chạy năm thư mục theo thứ tự. Kịch bản tạo một POI, một tour đã xuất bản và một lượt check-in 42 điểm. Nếu máy chậm, đợi đồng bộ và chạy lại hai thư mục cuối.

[Collection Check-in giả lập](../postman/HeritageQuest.postman_collection.json) dùng với [kịch bản riêng](demo.md). Hai collection [Progress](../progress/postman/heritage-progress-service.postman_collection.json) và [Reward](../reward-service/postman/Reward-Service.postman_collection.json) phục vụ chạy độc lập.
