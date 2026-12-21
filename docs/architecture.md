# Kiến trúc HeritageQuest

Sơ đồ dưới đây mô tả bản Docker dùng để nghiệm thu môn học. [Bản Internet](operations.md) dùng cùng giao diện và lưu dữ liệu riêng trên D1. Các lời gọi nghiệp vụ của bản Internet chạy trong một Worker.

## Năm dịch vụ nghiệp vụ và một Gateway dùng chung

Năm thành viên phụ trách năm dịch vụ trong [bảng phân công](acceptance.md). Mỗi dịch vụ có mã nguồn, cấu hình, Dockerfile, bộ kiểm thử và vòng đời triển khai riêng. Gateway xác thực và định tuyến. Auth nằm trong cùng tiến trình Gateway.

## Đăng nhập và kiểm tra phiên tại Gateway

```mermaid
sequenceDiagram
    actor U as Trình duyệt
    participant G as Gateway tích hợp Auth
    participant D as HQ_Auth
    participant B as Dịch vụ nghiệp vụ
    U->>G: POST /api/v1/auth/login hoặc guest
    G->>D: Kiểm tra tài khoản hoặc tạo khách và lưu phiên
    D-->>G: Mã người dùng, vai trò, mã phiên
    G-->>U: JWT và cookie HttpOnly
    U->>G: Gọi API nghiệp vụ với JWT
    G->>G: Kiểm tra chữ ký, hạn và quyền
    G->>D: Đối chiếu sid, người dùng, vai trò và hạn phiên
    alt Phiên hợp lệ
        G->>B: Chuyển yêu cầu với danh tính do Gateway xác minh
        B-->>G: Kết quả
        G-->>U: Phản hồi API
    else Phiên hết hạn hoặc đã thu hồi
        G-->>U: 401 SESSION_ENDED
    else Không kiểm tra được phiên
        G-->>U: 503 AUTH_UNAVAILABLE
    end
```

`AuthController` xử lý [bảy thao tác tài khoản](auth.md). `Accounts` quản lý giao dịch trên SQL Server. `Identity` gọi trực tiếp `SessionVerifier` cho JWT có `sid`. JWT kiểm thử do người vận hành cấp không gắn phiên trình duyệt. Trước khi chuyển tiếp, Gateway bỏ cookie và Bearer rồi ghi đè hai header danh tính.

## Sequence · một lần check-in
```mermaid
sequenceDiagram
    actor U as Du khách
    participant G as Gateway
    participant C as Check-in
    participant T as Tour và Quest
    participant P as POI
    participant D as HQ_CheckIn
    participant W as Bộ đồng bộ Check-in
    participant H as Progress
    U->>G: POST verify + JWT + key
    G->>G: Xác minh JWT, kiểm tra quyền và phiên trình duyệt
    G->>C: JSON + danh tính đã xác thực + key
    C->>D: Khóa theo user, tra lần gửi trước
    alt Đã xử lý
        C-->>U: Qua Gateway, kết quả đã lưu hoặc 409 nếu đổi payload
    else Khóa mới
        C->>T: verify(tour,quest,user)
        T->>H: Tra các nhiệm vụ đã hoàn thành theo user và tour
        T-->>C: Thành viên, quest, poiId, điểm
        C->>P: geofence(poiId)
        P-->>C: Tọa độ, trạng thái, bán kính
        C->>C: Áp dụng điều kiện và Haversine
        C->>D: Commit quyết định và CheckIn PENDING nếu hợp lệ
        C-->>U: Qua Gateway, 201 hoặc lỗi nghiệp vụ
    end
    W->>D: Nhận một CheckIn đến hạn
    W->>H: POST progress/check-in với key = checkInId
    alt Progress xác nhận
        W->>D: SYNCED
    else Lỗi tạm thời
        W->>D: Đặt giờ thử lại hoặc REVIEW khi hết lượt
    end
```

## SOA · ranh giới sở hữu
```mermaid
flowchart LR
    U[React hoặc Postman] --> G[API Gateway tích hợp Auth]
    G --- AD[(HQ_Auth)]
    subgraph Services[Năm dịch vụ nghiệp vụ]
        P[POI Content]
        T[Tour và Quest]
        C[Check-in Verification]
        H[Progress]
        R[Reward]
    end
    G --> P & T & C & H & R
    C -->|GET verify| T
    C -->|GET geofence| P
    T -->|Kiểm tra điểm khi xuất bản| P
    T -->|Đăng ký chặng và kiểm tra tiến độ| H
    P -->|Kiểm tra quyền đọc| H
    C -->|POST check-in| H
    H -->|POST grant, gửi lại qua outbox| R
    P --- PD[(HQ_POIContent)]
    T --- TD[(HQ_TourQuest)]
    C --- CD[(HQ_CheckIn)]
    H --- HD[(heritage_progress)]
    R --- RD[(HQ_Reward)]
```

## Component · Check-in Verification
```mermaid
flowchart TD
    API[CheckinController] --> V[Verification / transaction]
    V --> Rules[Rules và Geofence]
    V --> Client[Partners]
    Client --> HTTP[HttpPartners]
    V --> Attempts[(CheckInAttempts)]
    V --> Visits[(CheckIns)]
    Worker[ProgressDelivery] --> Visits
    Worker --> Sender[ProgressClient]
    Sender --> HTTP
    HTTP --> Remote[REST nội bộ]
```

## Deployment · bản web cục bộ

```mermaid
flowchart LR
    B[Trình duyệt hoặc Postman] -->|localhost 5180| N
    subgraph Net[Mạng riêng Docker Compose]
        N[Nginx và React] -->|/api/| G[Gateway 8080 tích hợp Auth]
        G --> C[Check-in 8080 · checkin/Dockerfile]
        G --> P[POI 8081 · poi/Dockerfile]
        G --> T[Tour 8082 · tour/Dockerfile]
        G --> H[Progress 8083 · progress/Dockerfile]
        G --> R[Reward 8085 · reward-service/Dockerfile]
        C --> T & P & H
        T --> P & H
        P --> H
        H --> R
        G -->|HQ_Auth| S[SQL Server 2022]
        C & T & P & H & R --> S
        Init[db-init và progress-init] --> S
        S --- Vol[(Volume dữ liệu)]
    end
```

Bản cục bộ ghép compose.yaml, compose.progress.yaml, compose.deploy.yaml và compose.local-login.yaml. Cổng 8080 của Gateway và Check-in thuộc hai container khác nhau. Mỗi dịch vụ chỉ mở kết nối tới database của mình. Các lời gọi nội bộ dùng DNS Docker. Bản HTTPS thêm Caddy và dùng cookie Secure. Xem [vòng đời phiên](auth.md). Cấu hình chỉ dùng compose.yaml dành cho thử lỗi có Tour và Progress giả lập.

## Sequence · xuất bản tour

```mermaid
sequenceDiagram
    actor A as Người tổ chức
    participant T as Tour qua Gateway
    participant P as POI
    participant D as Progress
    A->>T: Xuất bản kèm revision
    T->>T: Khóa bản nháp và kiểm tra chủ sở hữu
    T->>P: Lấy danh mục nhìn thấy với quyền du khách
    alt Điểm không hợp lệ
        T-->>A: 422 và giữ nháp
    else Điểm hợp lệ
        T->>D: PUT definition với mã chặng và nội dung
        D->>D: Ghi tổng chặng và quy tắc mở khóa
        alt Đã xác nhận
            D-->>T: Trả số chặng
            T->>T: Chuyển sang PUBLISHED và tăng revision
            T-->>A: 200
        else Chưa xác nhận
            T-->>A: 503 và giữ nháp để gửi lại
        end
    end
```

Nếu mất phản hồi sau khi Progress ghi dữ liệu, lần xuất bản tiếp theo thay thế quy tắc của cùng tour khi tour chưa có tiến độ. Quy tắc đã ghi cho một bản nháp bị bỏ sau lỗi mạng có thể còn trong Progress, nhưng du khách không thể tham gia tour nháp.
