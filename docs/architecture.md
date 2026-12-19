# Kiến trúc HeritageQuest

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
    U[React hoặc Postman] --> G[API Gateway]
    G --> P[POI Content]
    G --> T[Tour và Quest]
    G --> C[Check-in Verification]
    G --> H[Progress]
    G --> R[Reward]
    C -->|GET verify| T
    C -->|GET geofence| P
    T -->|Kiểm tra thứ tự| H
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

## Deployment · cấu hình demo đã triển khai
```mermaid
flowchart LR
    Browser[Trình duyệt] -->|localhost 5173| N[Nginx và bản build React]
    Postman -->|localhost 8080| G[Gateway]
    subgraph Net[Mạng Docker Compose]
        N -->|/api/| G
        G --> C[Check-in]
        G --> P[POI Content]
        C --> P
        P --> S
        G --> F[Tour fixture]
        G --> H[progress-fixture]
        G --> R[Reward]
        R --> S
        C --> F
        C --> H
        C --> S[SQL Server 2022]
        Init[db-init] --> S
        S --- Vol[(Volume dữ liệu)]
        H --- Receipt[(Volume receipt demo)]
    end
```

Với `compose.progress.yaml`, Gateway và Check-in gọi Progress thật trên cổng nội bộ 8083. Progress ghi tiến độ và yêu cầu trao thưởng trong cùng transaction, rồi gửi yêu cầu đến Reward trên cổng 8085. Tour chạy tại tour:8082 và POI tại poi:8081. Bản triển khai web ghép thêm compose.deploy.yaml, chỉ công bố cổng web 5180 trên loopback và không cần fixture.
