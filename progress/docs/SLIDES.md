# HeritageQuest — Slide báo cáo: Progress Service (Đào Danh Huy)

> Tài liệu này là dàn ý + nội dung từng slide cho phần báo cáo của Huy.
> File .pptx sẽ làm sau theo dàn ý này (mẫu slide của nhóm, font Be Vietnam Pro).
> Mỗi slide: tiêu đề + ý chính (nói khoảng 1–2 phút/slide).

---

## Slide 1 — Trang bìa
- Tiêu đề: **HeritageQuest — Progress Service**
- Phụ đề: Quản lý tiến độ và lịch sử trải nghiệm người dùng
- Nhóm 4 — Đào Danh Huy (phụ trách Progress Service)
- Ngày báo cáo: (điền sau)

## Slide 2 — Đặt vấn đề
- Hệ thống khám phá di sản qua nhiệm vụ tương tác: người dùng đi tour, check-in tại các điểm di sản (POI), hoàn thành nhiệm vụ, mở khóa nội dung, nhận thưởng.
- Vấn đề cần giải quyết: ai ghi nhận tiến độ khi check-in thành công? Làm sao không cộng điểm 2 lần khi mạng retry? Nội dung mở khóa khi nào? Thưởng trao ra sao nếu Reward Service đang lỗi?
- Trả lời: **Progress Service** — service độc lập, sở hữu toàn bộ dữ liệu tiến độ.

## Slide 3 — Vị trí trong kiến trúc SOA
- Sơ đồ 5 service + Gateway (vẽ theo bản đồ cổng: Gateway 8080, POI 8081, Tour 8082, **Progress 8083**, Check-in 8084, Reward 8085).
- Luồng chính: Tourist → Gateway → Check-in Service (xác thực 7 tiêu chí) → **Progress Service** (ghi nhận) → Reward Service (trao thưởng).
- Nguyên tắc: mỗi service 1 database logic riêng, không JOIN chéo DB, chỉ trao đổi qua API, chỉ lưu ID của service khác.

## Slide 4 — Thiết kế database (heritage_progress)
- Sơ đồ 8 bảng: `user_tour_progress`, `quest_progress`, `content_unlocks`, `content_unlock_rules`, `processed_checkins`, `experience_history`, `reward_outbox`, `tour_quest_count`.
- Điểm nhấn: bảng `processed_checkins` (idempotency), bảng `reward_outbox` (hàng đợi gửi thưởng), bảng `content_unlock_rules` (cấu hình mở khóa, không hard-code trong code).
- Ràng buộc: UNIQUE(user, tour), UNIQUE(user, tour, quest), UNIQUE(user, content).

## Slide 5 — API theo Contract v1.0
- Endpoint chính: `POST /internal/v1/progress/check-in` (header `Idempotency-Key` bắt buộc).
- Request/response mẫu đúng contract (lấy ví dụ tour-101 / quest-201 / 50 điểm → 33.3%).
- Envelope chuẩn: success `{success, data, message, timestamp}`, lỗi `{success, error:{code, message, details, timestamp, path}}`.
- API public cho Tourist: danh sách tour, chi tiết tour, nội dung đã mở khóa, lịch sử (phân trang).

## Slide 6 — Luồng xử lý check-in (Business Process)
- Dán sơ đồ Business Process (docs/diagrams/business-process.puml đã render).
- Nhấn mạnh thứ tự: validate → idempotency → kiểm tra quest đã hoàn thành (409) → cập nhật tiến độ → mở khóa → ghi lịch sử → tạo outbox trao thưởng — tất cả trong 1 transaction.

## Slide 7 — Chống trùng lặp (Idempotency)
- Vấn đề: mạng retry / Check-in Service gửi lại → cộng điểm 2 lần, mở khóa 2 lần.
- Giải pháp: bảng `processed_checkins` lưu `Idempotency-Key` + toàn bộ response JSON.
- Demo: gửi lại cùng key → trả 200 với response cũ, không xử lý lại (có sẵn trong Postman collection, request số 2).
- Trường hợp khác: quest đã COMPLETED với mã check-in khác → 409 CONFLICT.

## Slide 8 — Mở khóa nội dung + tính % tour
- Quy tắc mở khóa cấu hình trong bảng `content_unlock_rules` (theo quest / theo tour), không hard-code.
- Ví dụ: hoàn thành quest-201 Khuê Văn Các → mở `cnt-001-secret-audio`; hoàn thành tour → mở chứng nhận.
- Công thức: % = số quest hoàn thành / tổng số quest × 100 (1 chữ số thập phân).
- Tổng số quest lấy từ bảng `tour_quest_count` — Tour Service cập nhật qua API nội bộ (đề xuất contract v1.1).

## Slide 9 — Tích hợp Reward Service: outbox + retry
- Vấn đề: Reward Service có thể timeout / chết đúng lúc trao thưởng → không được mất yêu cầu.
- Giải pháp: Transactional Outbox — tạo bản ghi PENDING trong cùng transaction với check-in, gửi ngay sau đó; thất bại thì scheduler retry theo backoff 1p → 5p → 15p → 1h, tối đa 5 lần rồi DEAD, có API retry tay.
- Lưu ý trung thực: endpoint grant của Reward Service **chưa có trong contract v1.0** — hiện dùng endpoint giả định, cần chủ Reward Service chốt lại (ghi rõ trong README).

## Slide 10 — Giao diện Tourist
- Chụp màn hình giao diện (chạy local ở cổng 8083): chọn tour, thanh tiến độ %, danh sách nhiệm vụ với chip trạng thái, thẻ nội dung đã mở khóa, dòng thời gian lịch sử.
- Nhấn mạnh: giao diện gọi API public qua Gateway; bản demo nhập mã user bằng tay.

## Slide 11 — Kiểm thử
- Unit test (JUnit 5 + Mockito): luồng check-in (mới / trùng key / 409), tính %, quy tắc mở khóa, backoff + retry outbox, controller (envelope, mã lỗi).
- Kiểm thử tay bằng Postman collection (6 request internal + 5 request public, có sẵn ví dụ đúng contract).
- Chạy: `./mvnw test` (kèm ảnh kết quả test).

## Slide 12 — Demo trực tiếp (kịch bản 3 phút)
1. Mở Swagger UI, gọi check-in quest-202 cho usr-888 → 201, % lên 50.0, mở khóa cnt-002.
2. Gửi lại cùng Idempotency-Key → 200, % không đổi.
3. Gửi mã check-in khác cho quest-201 đã hoàn thành → 409.
4. Mở giao diện Tourist: thanh tiến độ 50%, quest-202 đã hoàn thành, nội dung mới xuất hiện.
5. (Nếu Reward Service đã chạy) kiểm tra bảng reward_outbox: trạng thái SENT.

## Slide 13 — Khó khăn & hướng phát triển
- Khó khăn: endpoint trao thưởng của Reward Service chưa chốt trong contract v1.0; tổng số quest của tour không có trong payload check-in nên phải thêm bảng + API riêng.
- Hướng phát triển: thêm event-driven (message broker) thay cho gọi Feign đồng bộ; thêm bảng xếp hạng (leaderboard) theo điểm; thông báo realtime khi mở khóa nội dung.
- Cảm ơn thầy cô và các bạn — phần hỏi đáp.

---

## Ghi chú cho người trình bày
- Khi nói về outbox, nhấn mạnh "không mất yêu cầu trao thưởng" — đó là điểm kỹ thuật chính của phần này.
- Khi bị hỏi "sao không gọi thẳng Reward Service luôn?", trả lời: gọi thẳng thì lúc Reward Service chết là mất yêu cầu; outbox đảm bảo yêu cầu được lưu trước rồi mới gửi, gửi lỗi thì retry sau.
- Khi bị hỏi về endpoint grant giả định: thừa nhận rõ là giả định, đã ghi trong README và đang chờ chủ Reward Service chốt — không nói dối là đã chốt.
