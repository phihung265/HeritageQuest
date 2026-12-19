# Hướng dẫn chạy Tour & Quest Service (local, Windows)

1. Mở SSMS, chạy `src/main/resources/schema.sql` rồi `src/main/resources/data.sql`
   (tạo DB `heritage_tour`, bảng + dữ liệu mẫu tour-101/tour-102).
2. Trong thư mục `tour`, copy `src/main/resources/application-local.properties.example`
   thành `application-local.properties` (cùng thư mục resources), điền mật khẩu `sa`
   của máy bạn. Máy dùng SQLEXPRESS thì đổi dòng URL theo ghi chú trong file.
   Không commit file này (đã có trong .gitignore), không chụp màn hình chứa mật khẩu.
3. Mở terminal trong thư mục `tour`, chạy test trước:
   `.\mvnw.cmd test`
4. Chạy service:
   `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`
   (PowerShell phải để dấu ngoặc kép quanh `-D...`.)
5. Mở http://localhost:8082/ (giao diện Tourist/Admin),
   http://localhost:8082/swagger-ui.html (Swagger),
   thử verify: http://localhost:8082/internal/v1/tours/tour-101/quests/quest-201/verify?userId=usr-888
6. Dừng service: Ctrl+C trong terminal đang chạy.

Đưa lên repo chung: đặt thư mục này tên `tour/` ở gốc repo (cạnh `progress/`),
tạo branch riêng rồi mở PR, không sửa `compose.yaml` chung trong PR này;
phần tích hợp compose ghi trong README để Hùng chốt.
