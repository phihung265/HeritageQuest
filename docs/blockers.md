# Phụ thuộc để chạy tích hợp thật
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
