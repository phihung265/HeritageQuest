# HERITAGEQUEST – HỢP ĐỒNG API CHUẨN HÓA (API CONTRACT v1.0)
**Dự án:** HeritageQuest (SOA - Nhóm 4)  
**Người soạn:** Hoàng Nguyễn Phi Hùng (Team Lead / Integration Architect)  
**Ngày ban hành:** 11/11/2026 · **Áp dụng:** Toàn bộ 5 microservices  

---

### 1. QUY ƯỚC TIỀN TỐ URL (ROUTING CONVENTION)
* **API Công khai (Client -> Gateway -> Service):**  
  `https://api.heritagequest.vn/api/v1/{service-scope}/...`  
  *Gateway xử lý Auth (JWT), Rate limit, CORS, sau đó chuyển tiếp (strip prefix hoặc forward).*
* **API Nội bộ (Service-to-Service qua Docker DNS / Network nội bộ):**  
  `http://{service-name}:{port}/internal/v1/...`  
  *Chỉ phục vụ giao tiếp nội bộ giữa các container, cấm route trực tiếp ra ngoài Internet.*

---

### 2. QUY ƯỚC HEADERS BẮT BUỘC
| Header | Kiểu / Định dạng | Nơi cấp | Ý nghĩa & Quy định |
| :--- | :--- | :--- | :--- |
| **`Authorization`** | `Bearer <JWT_TOKEN>` | Client | Client gửi lên Gateway ở các request cần đăng nhập. |
| **`X-User-Id`** | `UUID` / `String` | Gateway | Gateway xác thực JWT xong sẽ trích xuất `sub` (User ID) và inject vào downstream header. Các service backend đọc trực tiếp header này, **không cần verify lại JWT**. |
| **`X-User-Role`** | `String` (`TOURIST`, `ORGANIZER`, `ADMIN`) | Gateway | Gateway trích xuất vai trò từ JWT và gắn vào downstream header để backend phân quyền nhanh. |
| **`Idempotency-Key`** | `UUID` v4 | Client / Caller | **Bắt buộc** với các lệnh `POST` quan trọng (Check-in, Ghi nhận Progress, Cấp Reward). Service nhận phải lưu key này (kèm TTL hoặc bảng transaction) để không xử lý lặp khi có retry mạng. |
| **`Content-Type`** | `application/json` | All | Định dạng body mặc định cho mọi request/response JSON. |

---

### 3. ĐỊNH DẠNG DỮ LIỆU CHUẨN (RESPONSE ENVELOPE)

#### 3.1. Phản hồi thành công (Success Response - 2xx)
```json
{
  "success": true,
  "data": { ... },
  "message": "Thao tác thành công",
  "timestamp": "2026-11-11T08:30:00Z"
}
```

#### 3.2. Phản hồi lỗi chuẩn (Standard Error Envelope - 4xx / 5xx)
*Áp dụng đồng bộ cho cả Gateway và 5 service:*
```json
{
  "success": false,
  "error": {
    "code": "GEOFENCE_OUT_OF_RANGE",
    "message": "Vị trí của bạn nằm ngoài bán kính check-in cho phép.",
    "details": [
      {
        "field": "distance",
        "issue": "Khoảng cách thực tế là 125m, vượt quá bán kính tối đa 50m."
      }
    ],
    "timestamp": "2026-11-11T08:30:00Z",
    "path": "/api/v1/checkin/verify"
  }
}
```

#### 3.3. Bảng mã lỗi HTTP Status Code thống nhất
* `200 OK`: Truy vấn / cập nhật thành công.
* `201 Created`: Tạo mới tài nguyên thành công.
* `400 BAD REQUEST`: Sai định dạng tham số đầu vào.
* `401 UNAUTHORIZED`: Thiếu hoặc sai token JWT (thường do Gateway chặn).
* `403 FORBIDDEN`: Không có quyền truy cập tài nguyên (Role không đủ).
* `404 NOT FOUND`: Tài nguyên không tồn tại (POI, Quest, Tour ID sai).
* `409 CONFLICT`: Xung đột dữ liệu / Vi phạm Idempotency (ví dụ: đã check-in điểm này rồi).
* `422 UNPROCESSABLE ENTITY`: Lỗi logic nghiệp vụ (ví dụ: sai thứ tự Quest, GPS sai lệch).
* `500 INTERNAL SERVER ERROR`: Lỗi unhandled backend.
* `502 / 503 / 504`: Gateway lỗi kết nối tới downstream service hoặc timeout.

---

### 4. BA (03) API NỘI BỘ PHỤC VỤ CHECK-IN VERIFICATION SERVICE

Để thực hiện thẩm định check-in (Feature 3 do Hùng phụ trách), Check-in Service sẽ gọi 3 API nội bộ này:

#### API 1: Kiểm tra Geofence POI (Gọi sang POI Content Service – Kim Hải Long)
* **Endpoint:** `GET /internal/v1/pois/{poiId}/geofence`
* **Mục đích:** Check-in Service lấy tọa độ chuẩn và bán kính geofence để tính công thức Haversine.
* **Headers:** `Content-Type: application/json`
* **Response `200 OK`:**
```json
{
  "success": true,
  "data": {
    "poiId": "poi-001",
    "name": "Khuê Văn Các",
    "latitude": 21.0278,
    "longitude": 105.8355,
    "geofenceRadius": 50,
    "status": "ACTIVE"
  }
}
```
* **Lỗi tiềm ẩn:** `404 NOT_FOUND` (POI không tồn tại), `422 UNPROCESSABLE_ENTITY` (POI đang INACTIVE/bảo trì).

---

#### API 2: Xác minh Tour & Quest (Gọi sang Tour & Quest Service – Nguyễn Quang Huy)
* **Endpoint:** `GET /internal/v1/tours/{tourId}/quests/{questId}/verify?userId={userId}`
* **Mục đích:** Xác minh User đã đăng ký tham gia Tour (`TourParticipants`), Quest có hợp lệ, đúng thứ tự và thuộc Tour này không.
* **Headers:** `Content-Type: application/json`
* **Response `200 OK`:**
```json
{
  "success": true,
  "data": {
    "tourId": "tour-101",
    "questId": "quest-201",
    "poiId": "poi-001",
    "userId": "usr-888",
    "isParticipant": true,
    "questOrder": 1,
    "isActive": true,
    "expectedPoints": 50
  }
}
```
* **Lỗi tiềm ẩn:** `404 NOT_FOUND` (Quest/Tour không tồn tại), `403 FORBIDDEN` (User chưa tham gia tour này).

---

#### API 3: Ghi nhận Check-in thành công (Gọi sang Progress Service – Đào Danh Huy)
* **Endpoint:** `POST /internal/v1/progress/check-in`
* **Mục đích:** Sau khi Check-in Service xác thực 7 tiêu chí hợp lệ, bắn sự kiện sang Progress Service để cập nhật tiến độ, mở khóa nội dung và chuẩn bị kích hoạt phần thưởng.
* **Headers:**  
  * `Content-Type: application/json`  
  * `Idempotency-Key: <checkin_id_or_client_request_uuid>` *(bắt buộc để chống tăng điểm 2 lần)*
* **Request Body:**
```json
{
  "checkInId": "chk-9999",
  "userId": "usr-888",
  "tourId": "tour-101",
  "questId": "quest-201",
  "poiId": "poi-001",
  "verifiedAt": "2026-11-11T08:30:15Z",
  "earnedPoints": 50
}
```
* **Response `200 OK` / `201 Created`:**
```json
{
  "success": true,
  "data": {
    "tourProgressPercent": 33.3,
    "questStatus": "COMPLETED",
    "unlockedContentIds": ["cnt-001-secret-audio"],
    "isTourCompleted": false
  },
  "message": "Ghi nhận tiến độ check-in thành công."
}
```
* **Lỗi tiềm ẩn:** `409 CONFLICT` (Quest này đã được hoàn thành trước đó), `400 BAD_REQUEST`.

---

### 5. NGUYÊN TẮC CỐT LÕI KHI CODE
1. **Tuyệt đối không JOIN bảng chéo Database giữa các service.** Tham chiếu bằng ID kiểu String/UUID.
2. Mọi trường hợp thay đổi tham số hoặc URL trong hợp đồng này **phải thông báo lên nhóm và được nhóm trưởng phê duyệt** trước khi đẩy code.
3. Service nào bị lỗi phải trả đúng format lỗi ở mục **3.2** để Gateway và Frontend hiển thị chuẩn, không ném raw stack trace ra ngoài.
