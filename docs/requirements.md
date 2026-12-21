# HeritageQuest · Tổng quan và đặc tả yêu cầu

Nhóm 4, môn Phát triển phần mềm hướng dịch vụ. Tài liệu mô tả phiên bản ngày 21/12/2026 theo bảng phân công của nhóm. Các giới hạn số cụ thể dưới đây là lựa chọn triển khai để kiểm thử.

## Mục tiêu và phạm vi

Một du khách muốn khám phá di tích theo tuyến và lưu lại những gì đã xem. Người tổ chức muốn thay đổi nội dung và mở tuyến mới mà không phải triển khai lại phần mềm. HeritageQuest liên kết mỗi nhiệm vụ với một điểm tham quan (POI). Du khách hoàn thành theo thứ tự, đọc nội dung mở khóa và so sánh thành tích trong cùng tour.

Ứng dụng React gọi REST qua Gateway. Năm thành viên phụ trách lần lượt POI Content, Tour & Quest, Check-in, Progress và Reward. Mỗi dịch vụ có module Maven, image Docker, tài khoản SQL và database riêng. Xem [quy trình kiểm chứng](defense.md). Gateway tích hợp [mô-đun Auth](auth.md) và kết nối trực tiếp tới `HQ_Auth` để quản lý tài khoản và phiên. Người dùng có thể đăng ký bằng email hoặc chơi với tư cách khách rồi đăng ký để giữ tiến độ. Bản môn học hỗ trợ GPS giả lập. Phạm vi chưa bao gồm xác minh email, đặt vé, thanh toán hay chứng thực phần cứng GPS.

## Yêu cầu chức năng

| Mã | Tác nhân và dịch vụ | Điều kiện nghiệm thu |
|---|---|---|
| F00 | Hạ tầng chung, Gateway | Cho phép xem danh mục trước đăng nhập. Tạo phiên khách, đăng ký giữ tiến độ, đăng nhập, đổi mật khẩu, kiểm tra và thu hồi phiên. |
| F01 | Người tổ chức, POI Content | Tạo và sửa tên, mô tả, ảnh, bài đọc, tọa độ, bán kính. Có thể tạm đóng, ẩn và hiện lại. Chủ khác không được sửa. |
| F02 | Du khách, POI Content | Xem mô tả công khai. Yêu cầu bài đọc trước khi mở bị từ chối tại máy chủ. Điểm ẩn không hiện trong danh sách. |
| F03 | Người tổ chức, Tour & Quest | Tạo, chỉnh sửa, xóa bản nháp. Thêm, đổi thứ tự hoặc bỏ chặng, đặt điểm. Chỉ xuất bản sau khi kiểm tra POI và đồng bộ Progress. |
| F04 | Du khách, Tour & Quest | Xem danh sách và chi tiết tour đã xuất bản. Tham gia nhiều lần vẫn có một bản ghi. |
| F05 | Du khách, Check-in | Gửi vị trí, thời gian, độ chính xác và mã chặng. Chỉ ghi nhận lần hợp lệ đầu tiên. |
| F06 | Du khách, Progress | Xem trạng thái, phần trăm, lịch sử, bài đọc đã mở. Dùng cùng danh tính để tiếp tục tour sau khi tải lại. |
| F07 | Du khách, Reward | Xem điểm tích lũy, huy hiệu và xếp hạng theo tour. Một chặng chỉ cấp điểm một lần. |
| F08 | Quản trị viên | Quản lý mọi POI, quản lý bản nháp của nhóm, cấu hình huy hiệu. Tour đã phát hành có thể sao chép thành bản nháp. |

## Quy trình nghiệp vụ

1. Người tổ chức lưu nội dung và ảnh vào POI. Tour lưu danh sách chặng theo thứ tự. Mỗi chặng tham chiếu một mã POI duy nhất trong tour.
2. Khi xuất bản, Tour kiểm tra điểm đang hoạt động và gửi số chặng cùng các mã bài đọc cho Progress. Nếu chưa nhận xác nhận, tour vẫn ở trạng thái nháp. Khi cần thay đổi một tuyến đã xuất bản, tạo bản sao để giữ lịch sử của người tham gia.
3. Du khách chọn tour, tham gia và gửi vị trí ở chặng tiếp theo. Gateway xác minh JWT và kiểm tra phiên trình duyệt trong `HQ_Auth`. Check-in kiểm tra thành viên, nhiệm vụ và thứ tự, POI hoạt động, khoảng cách, sai số, thời gian, và việc chặng đã hoàn thành hay chưa.
4. Check-in trả biên nhận và chuyển sự kiện cho Progress. Progress tính tỷ lệ số chặng đã hoàn thành trên tổng số chặng, lưu lịch sử, mở bài đọc nếu có và ghi yêu cầu cấp thưởng. Reward cập nhật thành tích. Trình duyệt đọc lại kết quả sau đồng bộ.
5. Nếu kết nối bị ngắt, trình duyệt gửi lại nguyên yêu cầu với cùng khóa. Mỗi dịch vụ ghi dữ liệu của mình trong một giao dịch cục bộ. [Sơ đồ tuần tự](architecture.md) mô tả các lần gửi lại.

## Sơ đồ ca sử dụng

```mermaid
flowchart LR
    V[Du khách]
    O[Người tổ chức]
    A[Quản trị viên]
    subgraph HQ[HeritageQuest]
      U0([Mở phiên khách hoặc đăng nhập tại Gateway])
      U1([Xem và tham gia tour])
      U2([Check-in theo thứ tự])
      U3([Xem lịch sử và đọc bài])
      U4([Xem thành tích và xếp hạng])
      U5([Quản lý điểm và nội dung])
      U6([Soạn và xuất bản tour])
      U7([Quản lý huy hiệu])
    end
    V --> U0 & U1 & U2 & U3 & U4
    O --> U0 & U5 & U6
    A --> U0 & U1 & U2 & U3 & U4 & U5 & U6 & U7
```

| Ca sử dụng | Điều kiện trước | Kết quả và ngoại lệ |
|---|---|---|
| U0 | Trình duyệt cùng nguồn | Gateway cấp JWT và cookie. Khi khách đăng ký, hệ thống giữ nguyên mã người dùng và tiến độ. |
| U1 | JWT hợp lệ, tour đã xuất bản | Tạo hoặc giữ tư cách thành viên. Tour nháp trả 404. |
| U2 | Đã tham gia, vị trí mới, khóa UUID v4 | Thành công trả 201 và mã check-in. Sai thứ tự hoặc ngoài vùng trả 422. Gửi lại đúng khóa và dữ liệu trả kết quả cũ. |
| U3 | Danh tính có quyền đọc | Lịch sử theo tour, bài đọc dùng lại theo tài khoản. Chưa mở trả 403. Điểm ẩn trả 404. |
| U4 | Đã đăng nhập | Xem điểm và huy hiệu cá nhân. Bảng xếp hạng chỉ tính giao dịch của tour chọn. |
| U5 | ADMIN hoặc chủ POI | Phiên bản mới tăng sau khi sửa. Sửa chéo trả 403, bản cũ trả 409. |
| U6 | ADMIN hoặc chủ bản nháp | Danh sách có 1–30 chặng khi xuất bản. Trùng POI hoặc điểm đã ẩn trả 422. Xung đột phiên bản trả 409, phản hồi sai trả 502, mất kết nối sau khi thử lại trả 503. Bản nháp được giữ. |
| U7 | ADMIN | Lưu quy tắc theo số chặng hoặc hoàn tất tour. Vai trò khác bị chặn tại Gateway. |

## Sơ đồ hoạt động

```mermaid
flowchart TD
    S((Bắt đầu)) --> T[Tham gia tour]
    T --> Q[Chọn chặng chưa hoàn thành đầu tiên]
    Q --> P[Lấy vị trí và thời gian]
    P --> R{Đủ điều kiện?}
    R -->|Không| E[Thông báo nguyên nhân]
    E --> Q
    R -->|Có| C[Ghi check-in và trả biên nhận]
    C --> D{Progress xác nhận?}
    D -->|Có| H[Ghi tiến độ và mở nội dung]
    D -->|Lỗi tạm thời| W{Còn lượt gửi?}
    W -->|Có| D
    W -->|Hết| M[Đối soát thủ công]
    H --> B[Ghi yêu cầu thưởng trong cùng giao dịch]
    B --> G{Reward xác nhận?}
    G -->|Chưa| O[Đặt lịch gửi lại hoặc đối soát khi hết lượt]
    G -->|Có| A[Hiển thị thành tích]
    B --> F{Đủ chặng?}
    F -->|Chưa| Q
    F -->|Có| Z((Hoàn tất))
```

## Yêu cầu phi chức năng

- **Phân tách dữ liệu.** Mỗi tài khoản ứng dụng chỉ thao tác trên database của dịch vụ mình. Gọi REST khi cần dữ liệu bên ngoài. Xem [ERD](data-model.md).
- **Phân quyền.** Gateway ghi đè header danh tính theo JWT và giới hạn 120 yêu cầu mỗi phút cho một người dùng trên một instance. Bản triển khai cục bộ chỉ mở cổng web trên loopback. Giữ bí mật trong `.env`.
- **Độ tin cậy.** Mỗi yêu cầu check-in dùng một UUID v4. Đổi nội dung mà giữ khóa trả 409. Sau sáu lần gửi Progress thất bại tạm thời, Check-in chuyển REVIEW. Progress có hàng đợi riêng khi Reward chưa nhận.
- **Định vị.** Backend tính khoảng cách Haversine theo mét, mặc định nhận sai số tối đa 50 m, tuổi mẫu tối đa 120 giây và đồng hồ nhanh tối đa 15 giây. GPS trình duyệt có thể bị giả. Chưa đo sai số thực địa.
- **Khả năng sử dụng.** Giao diện tiếng Việt có thông báo lỗi, lựa chọn thử lại, trình đọc khi thiết bị hỗ trợ và bố cục điện thoại. Chức năng nhận vị trí cần localhost hoặc HTTPS.
- **Kiểm chứng.** [Kế hoạch kiểm thử](acceptance.md) ánh xạ yêu cầu vào ca kiểm thử và các bằng chứng có thể chạy lại.
