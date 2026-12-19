# Tài khoản và phiên trong API Gateway

## Dành cho người dùng

- **Đăng nhập → Chưa có tài khoản? Đăng ký** để tạo tài khoản bằng tên hiển thị, email và mật khẩu. Mật khẩu dài ít nhất 10 ký tự, tối đa 72 byte UTF-8. Đăng ký tạo tài khoản du khách và mở phiên ngay.
- **Vào trải nghiệm** để chơi với tư cách khách. Tải lại trang trên cùng trình duyệt sẽ tiếp tục phiên còn hiệu lực. Dùng cùng địa chỉ truy cập, chẳng hạn `http://localhost:5180`. Cookie của localhost và 127.0.0.1 được lưu riêng.
- **Khách → Đăng ký và giữ tiến độ** để lưu hành trình vào tài khoản mới. Auth giữ nguyên userId khi thêm thông tin đăng nhập. Các chặng, điểm, bài đọc, lịch sử và huy hiệu vẫn thuộc về người chơi. Nếu email đã dùng, khách có thể thử email khác. Hệ thống không tự gộp hai người dùng.
- **Hồ sơ** hiển thị mã người dùng, vai trò, email và tên. Có thể sửa tên, đổi mật khẩu và đăng xuất. Đổi mật khẩu yêu cầu mật khẩu cũ và đóng các phiên khác. Đăng xuất khi còn là khách sẽ mất quyền truy cập phiên khách đó.
- Các tài khoản thử cũ chỉ có mã người dùng trong dữ liệu nghiệp vụ vẫn được bảo toàn. Hệ thống không tự nhận một mã có sẵn theo tên hay email do người đăng ký nhập.

## Dành cho người vận hành

Chạy `./scripts/setup.ps1` khi nâng cấp. Script bổ sung `AUTH_DB_PASSWORD` vào `.env`. Lưu file này ở nơi riêng cùng bản sao lưu. Tác vụ `db-init` chạy `infra/sql/init.sh` để tạo `HQ_Auth`, các bảng và tài khoản SQL `hq_auth` theo [auth.sql](../infra/sql/auth.sql). Gateway chạy các [thao tác tài khoản](../gateway/src/main/java/vn/hq/gateway/auth) ngay trong WebFlux. JDBC và BCrypt chạy trên luồng `boundedElastic` để tránh chặn luồng mạng. Khi sao lưu về sau, cần sao lưu cả `HQ_Auth` cùng các database nghiệp vụ.

Người đăng ký luôn có vai trò TOURIST. Hệ thống không tạo sẵn mật khẩu quản trị. Sau khi xác minh người nhận quyền, đối chiếu mã người dùng trong **Hồ sơ** rồi chạy một lệnh tương ứng từ thư mục dự án trên máy vận hành. Thay phần trong dấu ngoặc nhọn bằng mã thực tế.

```powershell
./scripts/set-auth-role.ps1 -UserId '<mã người dùng>' -Role ORGANIZER
./scripts/set-auth-role.ps1 -UserId '<mã người dùng>' -Role ADMIN
./scripts/set-auth-role.ps1 -UserId '<mã người dùng>' -Role TOURIST
```

Mỗi lệnh đóng tất cả phiên của người nhận. Người dùng đăng nhập lại để nhận vai trò mới. Script mặc định dùng project `heritagequest-web`. Khi thử trên Compose riêng, truyền `-Project hq-course-test`. Không cấp quyền chỉ dựa vào địa chỉ email. Bản môn học chưa gửi thư xác minh hoặc thư đặt lại mật khẩu.

## Nâng cấp từ phiên bản tách Auth

Sao lưu toàn bộ cơ sở dữ liệu trước khi cập nhật. Giữ nguyên volume, `AUTH_DB_PASSWORD`, `JWT_SECRET`, hostname và đường dẫn cookie. Gateway dùng lại bảng `Accounts` và `Sessions`. Phiên cũ còn hiệu lực tiếp tục dùng được. Chạy `./scripts/deploy-web.ps1` ở thư mục gốc rồi kiểm tra `docker logs heritagequest-web-gateway-1`. Không cần sao chép tài khoản hay chạy lại thao tác cấp quyền.

## API xác thực tại Gateway

Web gửi POST cùng nguồn đến `/api/v1/auth/{thao tác}`, kèm `X-HQ-Auth: 1` và JSON khi có dữ liệu. Gateway từ chối yêu cầu thiếu header này với mã 403. Các thao tác trên phiên hiện tại dùng thêm `X-HQ-Session` chứa sessionId do Auth trả về. Quyền sử dụng phiên phụ thuộc vào cookie bí mật do trình duyệt quản lý.

| Thao tác | Dữ liệu gửi | Kết quả |
|---|---|---|
| guest | Không | Tạo khách và mở phiên |
| register | name, email, password | Tạo du khách hoặc chuyển phiên khách hiện tại sang tài khoản mới |
| login | email, password | Xác minh BCrypt và mở phiên |
| refresh | Không | Đổi refresh token và cấp access token mới. Khi mở trang chưa có phiên, trả authenticated=false |
| profile | name | Cập nhật tên hiển thị |
| password | currentPassword, password | Đổi mật khẩu, thu hồi mọi phiên cũ rồi mở phiên mới |
| logout | Không | Thu hồi phiên và xóa cookie |

Kết quả có `success` và `data` hoặc `error`. Phiên hợp lệ trả về account, sessionId, accessToken và expiresIn. Sai thông tin đăng nhập trả 401, email trùng trả 409, quá nhiều yêu cầu trả 429. Trình duyệt giữ JWT 10 phút trong bộ nhớ và làm mới trước khi hết hạn nếu tiếp tục sử dụng. Refresh token được gửi qua cookie HttpOnly, SameSite=Strict, giới hạn đường dẫn Auth. Bản HTTPS bật Secure. Hạn phiên tính từ lần gia hạn gần nhất là 7 ngày với khách, 30 ngày với thành viên.

Gateway xác minh JWT và dùng `SessionVerifier` để đối chiếu `sid`, người dùng, vai trò và hạn phiên trong `HQ_Auth`. Phiên hết hạn hoặc đã thu hồi trả 401. Khi không thể kiểm tra phiên, Gateway trả 503 và dừng yêu cầu trước khi đến dịch vụ nghiệp vụ. Script token.ps1 dành cho kiểm thử API và Postman vẫn dùng JWT trực tiếp, không gắn phiên trình duyệt. Không đưa khóa ký, cookie hay token vào Git và ảnh chụp.
