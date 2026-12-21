# Trạng thái bàn giao

## Bản tích hợp ngày 20/12/2026

- Năm dịch vụ nghiệp vụ chạy sau Gateway. Gateway trực tiếp quản lý tài khoản và phiên trên `HQ_Auth`. Xem [phân công](acceptance.md) và [sơ đồ](architecture.md).
- POI của Kim Hải Long đã có API danh sách, chi tiết, geofence, nội dung mở khóa, tạo, sửa, ẩn và hiện lại theo quyền. Tour đã có quản trị bản nháp, sắp xếp nhiệm vụ, xuất bản, danh sách, tham gia, xác minh thứ tự, điểm và liên kết POI. Cả hai dùng dữ liệu mẫu trên SQL Server. Xem [API catalog](catalog.md).
- Đã chạy đủ ba hành trình qua cổng web với 9 check-in, 12 lượt mở khóa, 410 điểm và 3 huy hiệu. Đã thử gửi lại, sai thứ tự, chưa tham gia và GPS ngoài bán kính. Cách chạy lại nằm trong [kịch bản demo](demo.md).
- Cần khảo sát tọa độ thực địa trước khi dùng GPS ở di tích. Dữ liệu hiện tại dùng để trình diễn. Các mục bên dưới ghi nhận tình trạng tại từng lần bàn giao trước đây.


## Bàn giao ngày 12/12/2026

| Phần việc | Kết quả và đầu vào cho lần ráp tiếp theo |
|---|---|
| Check-in, Progress, Reward | Đã nối qua Gateway và SQL Server. Một check-in gửi lại vẫn cấp 50 điểm. Reward trả lại cùng transactionId khi Progress gửi lại cùng UUID và payload. Nhiệm vụ cuối 0 điểm vẫn cấp huy hiệu hoàn thành tour. |
| POI · Kim Hải Long | Cần URL hoặc image có API geofence, mã POI, tọa độ và bán kính. Chạy `./scripts/test-poi.ps1 -BaseUrl <URL> -PoiId <ID>` từ mạng Docker. |
| Tour · Nguyễn Quang Huy | Cần URL hoặc image cùng bộ user, tour, quest và POI trùng với dữ liệu POI bàn giao. Kiểm tra quyền tham gia, nhiệm vụ đang hoạt động và số điểm bằng `./scripts/test-tour.ps1`. Chốt cách Tour báo nhiệm vụ sai thứ tự. |
| Ráp hệ thống · Hoàng Nguyễn Phi Hùng | Thay `POI_URL` và `TOUR_URL` bằng địa chỉ đã kiểm tra. Chạy lại check-in trong và ngoài vùng, đối chiếu tiến độ, điểm và huy hiệu qua Gateway. Bộ fixture đã kiểm tra dùng `tour-101 / quest-201 / poi-001`, 50 điểm và bán kính 50 m. |

**Kết quả thử phục hồi ngày 12/12.** Khi Reward dừng, Progress ghi nhận nhiệm vụ và lưu sự kiện `REWARD_FAILED`. Sau khi Reward hoạt động trở lại, scheduler tự gửi lại yêu cầu đã lưu. API `/api/v1/rewards/me` trả đúng 50 điểm. Có thể chạy lại bằng `./scripts/test-reward-handoff.ps1 -Web -Project hq-course-test -Recovery` trên [stack thử](acceptance.md).

## Mốc bàn giao ban đầu

| Chủ phần việc | Bàn giao cần thiết | Cần trước |
|---|---|---|
| Kim Hải Long | POI image, URL public và API geofence với POI active/inactive có dữ liệu mẫu | 14/12 |
| Nguyễn Quang Huy | Tour image, tour đã tham gia, quest và quy ước lỗi sai thứ tự | 14/12 |
| Đào Danh Huy | Progress image, replay an toàn theo checkInId, dữ liệu hoàn thành trước và quy ước 409 | 14/12 |
| Hoàng Tùng Lâm | Reward image và bằng chứng không cấp thưởng trùng khi Progress retry | 14/12 |
| Hoàng Nguyễn Phi Hùng | Đối chiếu các đề xuất contract, ráp Compose và chạy lại demo với image thật | 14–17/12 |

## Kiểm tra bàn giao Reward ngày 09/12/2026

- Bản tích hợp `6976527` chứa Reward `df1b257`. Trên volume mới, chạy `./scripts/setup.ps1` rồi `docker compose up -d --build gateway reward-service`. Kiểm tra bằng `docker compose ps -a` và `docker compose logs reward-service`.
- SQL Server healthy, db-init thoát 0 và Gateway khởi động. Reward thoát 1. SQL Server từ chối DDL tạo bảng badges vì tên cột rule: `Incorrect syntax near the keyword 'rule'.` Khi nạp dữ liệu mẫu, Reward báo `Invalid object name 'badges'.`
- Hoàng Tùng Lâm phụ trách xử lý lỗi khởi tạo schema Reward trên SQL Server. Sau khi có bản cập nhật, nhóm trưởng chạy lại trên volume mới, gửi hai lần cùng Idempotency-Key, đối chiếu transactionId và tổng điểm qua Gateway. Luồng có Progress thật còn chờ bàn giao.
