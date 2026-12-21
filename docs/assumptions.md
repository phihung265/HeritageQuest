# Quyết định tích hợp
- Bản tích hợp cập nhật ngày 21/12/2026. Bản web dùng dữ liệu demo của ba tour Hà Nội.
- SQL Server Developer 2022 dùng cho môi trường môn học. Năm dịch vụ dùng năm database nghiệp vụ. Gateway tích hợp Auth dùng thêm `HQ_Auth`. SQL Server có thể còn giữ `HQ_Progress` từ lần cài cũ, trong khi Progress thực tế đọc `heritage_progress`. Mỗi tiến trình chỉ dùng login của mình. `db-init` và `progress-init` chạy một lần khi khởi tạo.
- Gateway xác thực Bearer JWT, ghi đè X-User-Id và X-User-Role từ token. Bản web chỉ công bố cổng Nginx, các API đi qua Gateway. Lỗi theo mục 3.2 và mã HTTP theo mục 3.3 của contract.
- GPS trình duyệt có thể bị giả và sai số thay đổi theo thiết bị. Backend tự lấy tọa độ POI, kiểm tra khoảng cách, độ chính xác, tuổi mẫu và chống ghi trùng. Các kiểm tra này không chứng minh sự hiện diện tuyệt đối.
