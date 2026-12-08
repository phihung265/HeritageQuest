# Quyết định tích hợp
- Lịch thực hiện 08–17/12/2026, mốc đóng băng 18/12 theo yêu cầu hiện tại.
- SQL Server Developer 2022 dùng cho môi trường môn học. Năm database logic ở cùng instance, mỗi service chỉ được cấp user ở DB riêng. Init tạo DB và tài khoản Check-in. Các chủ service cung cấp migration và người dùng tương ứng cho phần còn lại.
- Gateway xác thực Bearer JWT, ghi đè X-User-Id và X-User-Role từ token. Chỉ Gateway mở cổng API. Lỗi theo mục 3.2 và mã HTTP theo mục 3.3 của contract.
- GPS trình duyệt có thể bị giả và sai số thay đổi theo thiết bị. Backend tự lấy tọa độ POI, kiểm tra khoảng cách, độ chính xác, tuổi mẫu và chống ghi trùng. Các kiểm tra này không chứng minh sự hiện diện tuyệt đối.
