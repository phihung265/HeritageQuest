# Mô hình dữ liệu các dịch vụ

Các sơ đồ ghi những trường dùng để nhận diện và kiểm tra luồng nghiệp vụ. Khóa ngoại chỉ nằm trong một cơ sở dữ liệu. Đường nét đứt chỉ liên hệ logic. Năm dịch vụ sở hữu năm database nghiệp vụ. Gateway dùng `HQ_Auth` cho tài khoản và phiên đăng nhập.

## Gateway tích hợp Auth · HQ_Auth

`Accounts` lưu userId, email, displayName, passwordHash, role và createdAt. Phiên khách có email và passwordHash rỗng (NULL). Email đăng ký là duy nhất. `Sessions` chứa sessionId, userId tham chiếu Accounts, refreshHash và expiresAt. Một tài khoản có thể có nhiều phiên. Khi nâng cấp khách, userId được giữ nguyên, xem [Auth](auth.md).

```mermaid
erDiagram
    Accounts ||--o{ Sessions : "mở phiên"
    Accounts {
        varchar userId PK
        nvarchar email
        nvarchar displayName
        varchar passwordHash
        varchar role
        datetime2 createdAt
    }
    Sessions {
        varchar sessionId PK
        varchar userId FK
        binary refreshHash UK
        datetime2 expiresAt
    }
```

## POI Content · HQ_POIContent

```mermaid
erDiagram
    Pois ||--o| POIContents : "bài đọc"
    Pois ||--o| POIImages : "ảnh đại diện"
    Pois {
        varchar poiId PK
        varchar ownerId
        nvarchar name
        nvarchar description
        float latitude
        float longitude
        int geofenceRadius
        varchar status
        bit hidden
        int revision
    }
    POIContents {
        varchar poiId PK,FK
        varchar contentId UK
        nvarchar story
    }
    POIImages {
        varchar poiId PK,FK
        nvarchar imageUrl
    }
```

[poi.sql](../infra/sql/poi.sql) giới hạn vĩ độ, kinh độ và bán kính, lập chỉ mục theo trạng thái hiển thị. Hai cột cũ về nội dung trong Pois chỉ phục vụ di chuyển dữ liệu. API lấy bài đọc từ POIContents. Xóa ảnh không làm mất điểm.

## Tour & Quest · HQ_TourQuest

```mermaid
erDiagram
    Tours ||--o{ Quests : "sắp thứ tự"
    Tours ||--o{ TourParticipants : "ghi danh"
    Tours {
        varchar tourId PK
        nvarchar name
        varchar ownerId
        varchar state
        int revision
    }
    Quests {
        varchar questId PK
        varchar tourId FK
        varchar poiId
        int questOrder
        int expectedPoints
        bit active
    }
    TourParticipants {
        varchar tourId PK,FK
        varchar userId PK
        datetime2 joinedAt
    }
```

[tour.sql](../infra/sql/tour.sql) đặt unique trên cặp tourId và questOrder. Tour dùng mã POI để tra cứu qua REST trước khi xuất bản. Bản nháp có thể rỗng. Mỗi lần lưu bản nháp thay danh sách nhiệm vụ trong một giao dịch. Mã chặng ổn định sau khi xuất bản.

## Check-in Verification · HQ_CheckIn

```mermaid
erDiagram
    CheckInAttempts |o..o| CheckIns : "biên nhận thành công"
    CheckInAttempts {
        nvarchar userId PK
        uuid requestKey PK
        char payloadHash
        int httpStatus
        nvarchar response
        datetime2 createdAt
    }
    CheckIns {
        uuid checkInId PK
        nvarchar userId
        nvarchar tourId
        nvarchar questId
        nvarchar poiId
        int earnedPoints
        datetime2 verifiedAt
        varchar syncState
        int tries
        datetime2 nextTry
    }
```

[checkin.sql](../infra/sql/checkin.sql) chỉ cho một check-in thành công với mỗi bộ userId, tourId và questId. Trường response chứa mã check-in nếu thành công. Bản ghi từ chối nghiệp vụ vẫn có thể dùng để phát lại phản hồi.

## Progress · heritage_progress

```mermaid
erDiagram
    tour_quest_count ||..o{ user_tour_progress : "mẫu số"
    user_tour_progress ||..o{ quest_progress : "đếm chặng"
    user_tour_progress ||..o{ experience_history : "nhật ký"
    processed_checkins ||..|| quest_progress : "ghi nhận"
    processed_checkins ||..o| reward_outbox : "yêu cầu thưởng"
    content_unlock_rules ||..o{ content_unlocks : "quy tắc cấp quyền"
    user_tour_progress ||..o{ content_unlocks : "lần mở đầu"
    tour_quest_count {
        varchar tour_id PK
        int total_quests
        int definition_revision
    }
    user_tour_progress {
        varchar id PK
        varchar user_id
        varchar tour_id
        int completed_quests
        int total_quests
        decimal progress_percent
        varchar status
    }
    quest_progress {
        varchar id PK
        varchar user_id
        varchar tour_id
        varchar quest_id
        varchar check_in_id
        varchar status
    }
    processed_checkins {
        varchar check_in_id PK
        varchar idempotency_key UK
        nvarchar response_json
    }
    content_unlock_rules {
        varchar id PK
        varchar tour_id
        varchar quest_id
        varchar content_id
        varchar trigger_type
    }
    content_unlocks {
        varchar id PK
        varchar user_id
        varchar tour_id
        varchar content_id
        varchar source
    }
    experience_history {
        varchar id PK
        varchar user_id
        varchar tour_id
        varchar event_type
        datetimeoffset created_at
    }
    reward_outbox {
        varchar id PK
        nvarchar payload_json
        varchar status
        int attempts
        datetimeoffset next_retry_at
    }
```

[Schema](../progress/src/main/resources/schema.sql) đặt unique trên người dùng và tour, trên người dùng và chặng trong tour, và trên người dùng và nội dung. Một bài đọc dùng chung nhiều tour chỉ có một lần mở đầu tiên. Mã check-in trong payload của hàng đợi dùng để đối chiếu khi gửi lại.

## Reward · HQ_Reward

```mermaid
erDiagram
    badges ||--o{ user_badges : "loại huy hiệu"
    reward_transactions ||--o{ user_badges : "lần cấp"
    badges {
        varchar code PK
        nvarchar name
        nvarchar description
        varchar rule
        int threshold
        bit active
    }
    user_badges {
        uuid id PK
        varchar user_id
        varchar badge_code FK
        uuid reward_transaction_id FK
    }
    reward_transactions {
        uuid id PK
        uuid idempotency_key UK
        varchar check_in_id UK
        varchar user_id
        varchar tour_id
        varchar quest_id
        int points
    }
    reward_write_lock {
        int id PK
    }
```

[Reward](../reward-service/src/main/java/com/heritagequest/reward_service) dùng JPA tạo bảng. Một người chỉ có một huy hiệu cho mỗi mã. Mỗi bộ người dùng, tour và chặng chỉ có một giao dịch. Bảng khóa điều phối ghi đồng thời. Điểm và xếp hạng tính từ giao dịch.
