# HeritageQuest · bàn giao 20/12/2026

Bắt đầu từ main 49d2149, nhánh codex/production-sql-operations. Tour đã tích hợp. Đối chiếu 2171e87 cho thấy các thay đổi SQL của Reward đã có trong main. Dùng RewardPanel tích hợp và giữ nguyên công việc nhóm. Xem [hướng dẫn vận hành](docs/operations.md).

## Trạng thái thực tế

| Môi trường | Kết quả |
|---|---|
| [Workers Free](https://hanoi.heritagequest-vn.workers.dev) | Đã triển khai và xác minh qua HTTPS. Worker hanoi, D1 heritagequest-hanoi, React và tài nguyên tĩnh. Phiên bản 73944dac-38b6-48e6-9b23-399510e3de8f sau đó 3cc00ce1-2e7c-4832-a931-ed935017b539. Khách giữ phiên và tour-102 sau redeploy. |
| Docker 5 dịch vụ + Gateway Auth | Build và thử trên máy, cấu hình HTTPS qua Caddy và SQL Server Express đã chạy ở môi trường cô lập. Chưa vận hành cụm Java trên máy chủ Internet. |
| [Sites v2](https://heritagequest-hanoi.hiro-hazakur-5097.chatgpt.site) | Demo riêng ở repo Sites, ba58feb. Đã xác minh khách giữ tour sau cập nhật. |

## Các vòng khắc phục và kiểm chứng

- SQL Server giữ giao dịch và dữ liệu hiện có. Tách seed, chuẩn hóa bảng Reward, bỏ quyền DDL thường trực, thêm chỉ mục và ghép lại SQL user khi restore. Cấu hình kết nối và health đi qua các DB thật.
- Docker build đã chạy 103 test Java, gồm Catalog 23, Gateway 15, Check-in 17, Progress 34 và Reward 14. Luồng xuyên dịch vụ, CRUD, phân quyền, trùng lặp, giao nhận thưởng, xuất bản chậm, cập nhật đồng thời và E2E Chrome đạt. Thử ngắt SQL trên QA cho kết quả 200 → 503 AUTH_UNAVAILABLE → 200 sau khôi phục. Lỗi do mất kết nối vẫn phải trả trạng thái dịch vụ không khả dụng.
- HTTPS thử trên catalog trống đã tạo được POI và tour rồi tham gia, mở khóa, hoàn thành 100% và nhận 42 điểm. Đã kiểm tra lại sau khi khởi động lại SQL và build web. Sáu backup COPY_ONLY có checksum, restore trên volume mới và CHECKDB đạt. Init chạy lại thành công và dữ liệu phục hồi có 42 điểm.
- Vite 6.4.6, TypeScript và production build đạt. npm audit ở web và edge đều báo 0. Wrangler local đã thử D1, 9 check-in, ba tour, 410 điểm, 3 huy hiệu, GPS, replay đồng thời, phiên, mật khẩu, thu hồi quyền, khóa xuất bản, kiểm tra chủ sở hữu và integrity_check. Cần khởi động lại Wrangler dev sau khi thay dist.
- URL Workers trả 200 cho trang chủ, health, explore với 9 địa điểm và 3 tour. API yêu cầu danh tính trả 401 khi thiếu phiên. Khách gọi quản trị và ghi khác nguồn trả 403. Chrome trên URL công khai đã tham gia, tải lại, chuyển từ khách sang tài khoản thử, đăng xuất và đăng nhập giữ tour. D1 export nhập lại vào SQLite đạt integrity_check, không có lỗi khóa ngoại. Không ghi điểm thử lên bảng xếp hạng công khai.
- Trên URL Workers và Sites, Chrome, Edge, Firefox, WebKit đều qua 320, 375, 390, 414, 768, 1024, 1366, 1440, 1920 và ngang 844×390. Kiểm tra trang chủ, modal, tìm kiếm, đăng nhập, tràn chiều ngang và thao tác chạm giả lập. Chưa thử trên điện thoại thật, GPS tại di tích hoặc Safari iOS thực tế.

## Tiếp tục theo thứ tự ưu tiên

1. Bảo quản khóa ký và pepper trong kho khóa độc lập và sao lưu D1 định kỳ. Chưa kiểm chứng khôi phục thảm họa toàn bộ Worker trên tài khoản mới. Tài khoản quản trị cần xác minh thủ công. Dữ liệu QA chỉ gồm danh tính tổng hợp và tour thử.
2. Duyệt workflow, cấp token CI tối thiểu qua GitHub environment và kiểm tra ngân sách Actions trước khi bật. YAML đã parse, chưa có lượt chạy GitHub hay rollback sự cố thật. PR preview chỉ chạy trong runner.
3. Theo dõi quota, đo độ trễ tại Việt Nam, tải đồng thời, kiểm tra thiết bị thật và cài cảnh báo nếu có dịch vụ miễn phí phù hợp. Không cam kết uptime 24/7. Không đồng bộ DB giữa ba bản. Chưa xác minh toàn bộ API nội bộ Java tương đương trên Worker.
