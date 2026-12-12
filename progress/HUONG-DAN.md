# HƯỚNG DẪN — Chạy Progress Service trên máy của Huy

> Service: Progress Service — HeritageQuest Nhóm 4 (Đào Danh Huy)
> Stack: Java 21 + Spring Boot 3.3.5 + SQL Server (database `heritage_progress`), cổng 8083.
>
> Quy ước trong file này:
> - **Mỗi bước đều ghi rõ công cụ** (SSMS / terminal / trình duyệt) và **thư mục** cần đứng.
> - **[CHỈ XEM]** = bước kiểm tra, không thay đổi gì. **[THAY ĐỔI]** = bước ghi dữ liệu / tạo file.
> - Mỗi bước ghi **kết quả mong đợi** — nếu khác thì dừng lại chụp màn hình gửi Muse.

---

## Bước 0 — Kiểm tra máy đã có gì [CHỈ XEM]

**Công cụ:** terminal (PowerShell hoặc Command Prompt).

```powershell
java -version
```

**Kết quả mong đợi:** hiện `openjdk version "21..."` (Java 21 trở lên).
Nếu chưa có Java 21: cài **Microsoft OpenJDK 21** (bản MSI, máy Huy đã cài từ bài BT04 — kiểm tra lại bằng lệnh trên).

Không cần cài Maven — project đã có sẵn Maven Wrapper (`mvnw.cmd`).

---

## Bước 1 — Copy thư mục service vào repo chung [THAY ĐỔI]

**Công cụ:** File Explorer.

1. Copy cả thư mục `progress-service` vào repo chung của nhóm, đặt cạnh các service khác (cùng cấp với `poi-service`, `tour-service`...).
2. Mở terminal, `cd` vào thư mục `progress-service` vừa copy.

**Kết quả mong đợi:** trong thư mục có `pom.xml`, `mvnw.cmd`, `src`, `README.md`.

---

## Bước 2 — Tạo database bằng SSMS [THAY ĐỔI]

**Công cụ:** SQL Server Management Studio (SSMS).

1. Mở SSMS, kết nối tới SQL Server trên máy của bạn (VD: `(local)\SQLEXPRESS` hoặc `localhost`).
2. Mở file `src\main\resources\schema.sql` (File → Open → File), bấm **Execute** (hoặc F5).
3. **Kết quả mong đợi:** cuối cửa sổ Messages hiện:
   `Đã tạo xong database heritage_progress và 8 bảng.`
4. Mở file `src\main\resources\data.sql`, bấm **Execute**.
5. **Kết quả mong đợi:** cuối Messages hiện:
   `Đã seed xong dữ liệu mẫu cho heritage_progress.`

**Kiểm tra nhanh [CHỈ XEM]:** trong SSMS, mở database `heritage_progress` → Tables → phải thấy 8 bảng: `user_tour_progress`, `quest_progress`, `content_unlocks`, `content_unlock_rules`, `processed_checkins`, `experience_history`, `reward_outbox`, `tour_quest_count`.
Chạy thử query này (New Query, chọn database `heritage_progress`):

```sql
SELECT * FROM dbo.tour_quest_count;
SELECT tour_id, quest_id, content_id, trigger_type FROM dbo.content_unlock_rules;
```

**Kết quả mong đợi:** `tour_quest_count` có 3 dòng (tour-101 = 4, tour-102 = 3, tour-103 = 2); `content_unlock_rules` có 12 dòng.

> Nếu chạy lại `schema.sql` / `data.sql` lần nữa cũng không sao — file đã viết để chạy lại được (có `IF NOT EXISTS`).

---

## Bước 3 — Sửa cấu hình kết nối local [THAY ĐỔI]

**Công cụ:** VS Code (hoặc Notepad), mở file `src\main\resources\application-local.properties`.

1. Chọn 1 trong 2 cách kết nối (xóa dấu `#` ở cách dùng, thêm `#` vào cách còn lại):
   - **Cách 1** (SQL Server cổng 1433): dùng dòng `jdbc:sqlserver://localhost:1433;...`
   - **Cách 2** (SQL Server Express đặt tên instance): dùng dòng có `instanceName=SQLEXPRESS`
   - Máy Huy đang dùng `(local)\SQLEXPRESS` → chọn **Cách 2**.
2. Điền mật khẩu `sa` của máy bạn vào dòng `spring.datasource.password=...`
   (mật khẩu SQL Server local — **không** commit file này lên repo chung nếu đã đổi khác giá trị mẫu).
3. Lưu file.

**Kiểm tra nhanh [CHỈ XEM]:** mở SSMS đăng nhập bằng `sa` + mật khẩu vừa điền — đăng nhập được là mật khẩu đúng.

---

## Bước 4 — Chạy test [CHỈ XEM]

**Công cụ:** terminal, đứng trong thư mục `progress-service`.

```powershell
.\mvnw.cmd test
```

Lần đầu chạy sẽ tải dependency từ Maven Central (mất vài phút, cần mạng).
**Kết quả mong đợi:** cuối log hiện `Tests run: ..., Failures: 0, Errors: 0` và `BUILD SUCCESS`.

> Nếu máy báo lỗi tải dependency, kiểm tra lại mạng rồi chạy lại lệnh trên.

---

## Bước 5 — Chạy service [THAY ĐỔI]

**Công cụ:** terminal, đứng trong thư mục `progress-service`.

```powershell
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

**Kết quả mong đợi:** log cuối hiện dòng tương tự:

```
Started ProgressServiceApplication ... Tomcat started on port 8083
```

Giữ nguyên cửa sổ terminal này (đừng tắt — tắt là service dừng).

---

## Bước 6 — Thử API bằng Swagger [CHỈ XEM]

**Công cụ:** trình duyệt, mở:

```
http://localhost:8083/swagger-ui.html
```

**Kết quả mong đợi:** trang Swagger hiện nhóm API "Internal — Progress" và "Public — Tourist Progress".

Thử 1 request check-in (mở mục `POST /internal/v1/progress/check-in` → **Try it out**):
- Header `Idempotency-Key`: nhập 1 UUID bất kỳ, VD: `11111111-2222-3333-4444-555555555555`
- Body:
  ```json
  {
    "checkInId": "chk-demo-001",
    "userId": "usr-888",
    "tourId": "tour-101",
    "questId": "quest-202",
    "poiId": "poi-002",
    "verifiedAt": "2026-11-11T08:30:15Z",
    "earnedPoints": 40
  }
  ```
- Bấm **Execute**.

**Kết quả mong đợi:** Response `201`, body:

```json
{
  "success": true,
  "data": {
    "tourProgressPercent": 50.0,
    "questStatus": "COMPLETED",
    "unlockedContentIds": ["cnt-002-audio-bia-tien-si"],
    "isTourCompleted": false
  },
  "message": "Ghi nhận tiến độ check-in thành công."
}
```

(Lưu ý: usr-888 đã hoàn thành quest-201 từ dữ liệu seed nên sau quest-202 là 2/4 = 50.0%.)

Thử gửi lại **đúng request đó với cùng Idempotency-Key** → phải trả **200** với cùng response, % không tăng thêm (chống trùng hoạt động).

---

## Bước 7 — Xem giao diện Tourist [CHỈ XEM]

**Công cụ:** trình duyệt, mở:

```
http://localhost:8083/
```

**Kết quả mong đợi:** trang "HeritageQuest — Tiến độ của tôi" hiện tour **Khám phá Văn Miếu – Quốc Tử Giám** với thanh tiến độ **50%**, quest-201 và quest-202 đã hoàn thành, nội dung `cnt-001` và `cnt-002` đã mở khóa, lịch sử có các sự kiện check-in / mở khóa.

---

## Bước 8 — Thử bằng Postman (tùy chọn) [CHỈ XEM]

**Công cụ:** Postman.

1. Import file `postman\heritage-progress-service.postman_collection.json`.
2. Biến `baseUrl` mặc định `http://localhost:8083`, `userId` = `usr-888`, `tourId` = `tour-101`.
3. Chạy thử các request theo thứ tự trong collection (đọc phần mô tả của từng request để biết kết quả mong đợi: 201 / 200 replay / 409 / 400).

---

## Sự cố thường gặp

| Triệu chứng | Cách xử lý |
|---|---|
| `java -version` báo không tìm thấy Java | Cài Microsoft OpenJDK 21 (MSI), đóng terminal cũ mở terminal mới rồi thử lại. |
| Service báo `Login failed for user 'sa'` | Sai mật khẩu trong `application-local.properties` — kiểm tra lại bằng SSMS (Bước 3). |
| Service báo `Cannot open database "heritage_progress"` | Chưa chạy `schema.sql` — làm lại Bước 2. |
| Service báo `Invalid object name 'user_tour_progress'` | `schema.sql` chạy chưa đủ (thiếu bảng) hoặc sai database — kiểm tra lại Bước 2, chắc chắn đã `USE heritage_progress`. |
| Check-in trả `500` khi Reward Service chưa chạy | **Bình thường.** Yêu cầu trao thưởng được lưu vào outbox (`PENDING`) và scheduler sẽ tự retry khi Reward Service lên. Kiểm tra bằng SSMS: `SELECT * FROM dbo.reward_outbox;` |
| Cổng 8083 đã bị chiếm (`Port already in use`) | Một instance service cũ còn chạy — tắt terminal cũ rồi chạy lại Bước 5. |

---

## Đẩy code lên repo chung (nhánh riêng + pull request)

**Công cụ:** terminal (Git) hoặc GitHub Desktop.

```powershell
git checkout -b feature/progress-service
git add progress-service
git commit -m "Progress Service: check-in, idempotency, unlock, reward outbox"
git push -u origin feature/progress-service
```

Sau đó lên GitHub tạo Pull Request vào nhánh chính của repo chung.
**Không commit** file `application-local.properties` nếu đã điền mật khẩu thật (file này chỉ để chạy local).
