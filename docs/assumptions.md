# Quyết định tích hợp
- Bản tích hợp cập nhật ngày 19/12/2026. Bản web dùng dữ liệu demo của ba tour Hà Nội.
- SQL Server Developer 2022 dùng cho môi trường môn học. Năm database logic ở cùng instance, mỗi service chỉ được cấp user ở DB riêng. db-init và progress-init chạy các script SQL và cấp tài khoản cho cả năm dịch vụ.
- Gateway xác thực Bearer JWT, ghi đè X-User-Id và X-User-Role từ token. Chỉ Gateway mở cổng API. Lỗi theo mục 3.2 và mã HTTP theo mục 3.3 của contract.
- GPS trình duyệt có thể bị giả và sai số thay đổi theo thiết bị. Backend tự lấy tọa độ POI, kiểm tra khoảng cách, độ chính xác, tuổi mẫu và chống ghi trùng. Các kiểm tra này không chứng minh sự hiện diện tuyệt đối.
