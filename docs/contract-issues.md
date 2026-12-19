# Các điểm cần chốt trong contract v1
Hợp đồng v1 giữ nguyên năm dịch vụ nghiệp vụ. Các phần bổ sung tại Gateway gồm [tài khoản và phiên](auth.md) và [danh mục công khai](catalog.md#xem-trước-trên-trang-chủ). Các đề xuất bên dưới đang chờ đối chiếu cùng chủ service.

| Vấn đề | Đề xuất tạm thời | Phụ trách / ảnh hưởng |
|---|---|---|
| Ví dụ lỗi nêu đường dẫn verify nhưng thiếu schema công khai | POST /api/v1/checkin/verify nhận tourId, questId, latitude, longitude, accuracy (mét), capturedAt (UTC). Lấy user từ Gateway và poiId từ Tour. Trả 201 với checkInId. | Hùng, frontend |
| Tour trả questOrder nhưng thiếu thứ tự hiện tại và trạng thái đã hoàn thành | Tour xác minh thứ tự và trả 422 khi sai. Dùng unique theo user, tour, quest tại Check-in. Bản tích hợp tra Progress trước khi nhận nhiệm vụ và trả 409 QUEST_COMPLETED nếu đã xong. | Quang Huy, Danh Huy, Hùng |
| Progress có thể trả 409 nhưng không phân biệt bản ghi trùng hay xung đột thật | Gửi UUID v4 checkInId làm key ổn định. Progress trả 200 cho cùng sự kiện, trả 409 CHECKIN_CONFLICT nếu đổi dữ liệu đã lưu và 409 QUEST_ALREADY_COMPLETED cho nhiệm vụ đã xong. Worker đưa 409 về REVIEW. | Danh Huy, Hùng |
| Thiếu bảng route public, quyền, issuer/audience JWT và chuẩn thời gian GPS | Tạm dùng scope pois, tours, quests, checkin, progress, rewards. Chốt với từng chủ service trước tích hợp. | Cả nhóm |
| API nội bộ có ví dụ envelope rút gọn | Đọc success và data khi thành công. Giữ envelope đầy đủ ở API public. | Cả nhóm |
