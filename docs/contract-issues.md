# Đối chiếu hợp đồng v1 với bản tích hợp

Mỗi dịch vụ sở hữu một [OpenAPI](openapi). Gateway xử lý [tài khoản và phiên](auth.md), [xem trước danh mục](catalog.md#xem-trước-trên-trang-chủ) và chuyển tiếp yêu cầu. Dùng [bảng nghiệm thu](acceptance.md) để kiểm tra lại các quyết định dưới đây trên Docker.

| Tình huống | Quy ước triển khai | Kiểm tra |
|---|---|---|
| Xác định người chơi | Gateway xác minh JWT, lấy danh tính từ phiên và thay các header nhận dạng do trình duyệt gửi. Token do Gateway phát hành có issuer `heritagequest`, audience `heritagequest-api`. | [Auth](../gateway/src/main/java/vn/hq/gateway/auth/Credentials.java), T01, T22, T25 |
| Nhận vị trí | [POST /api/v1/checkin/verify](openapi/checkin.json) nhận tourId, questId, latitude, longitude, accuracy theo mét và capturedAt dạng ISO 8601 có múi giờ. Dùng Idempotency-Key. Lấy poiId từ Tour. Trả 201 với checkInId. | [Quy tắc GPS](../checkin/src/main/java/vn/hq/checkin/Rules.java), T06–T07 |
| Gửi sai thứ tự | Tour tra tiến độ. Chưa tham gia trả 403, sai thứ tự trả 422, nhiệm vụ đã xong với khóa mới trả 409. Cùng khóa và cùng nội dung nhận lại biên nhận cũ. | [Tour](catalog.md), [thử gửi lại](../scripts/test-gateway.ps1) |
| Mất phản hồi từ Progress | Gửi lại cùng checkInId. Progress phân biệt cùng sự kiện với thay đổi dữ liệu (`CHECKIN_CONFLICT`) và hoàn thành trùng nhiệm vụ (`QUEST_ALREADY_COMPLETED`). Hai xung đột trả 409. | [Progress](../progress/src/main/java/com/heritagequest/progress/service/ProgressService.java), T08 |
| Hai tour qua cùng điểm | Ghi tiến độ và tính điểm theo tour. Mỗi người chỉ mở một lần cho mỗi contentId. Xác định tour mở đầu tiên trước khi lọc thư viện theo tour. | [SQL](../progress/src/main/resources/schema.sql), [Workers](../edge/progress.js), T27 |
| Phản hồi và gián đoạn | Đọc `success` và `data` hoặc `error`. Khi chưa xác minh được phiên do SQL tạm ngừng, trả 503 AUTH_UNAVAILABLE để người dùng thử lại. | [Web](../web/src/catalog.ts), T25, T28 |

Chạy `node scripts/check-contracts.cjs` để đối chiếu phương thức, đường dẫn và module với Postman. Script này không kiểm tra toàn bộ giá trị phản hồi. Cần chạy thêm các ca nghiệp vụ trên Docker và Workers riêng.
