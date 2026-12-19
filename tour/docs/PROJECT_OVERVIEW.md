# HeritageQuest — Project Overview

## 1. Giới thiệu
HeritageQuest là hệ thống khám phá di sản văn hóa thông qua nhiệm vụ tương tác,
xây dựng theo kiến trúc microservices (SOA, Nhóm 4). Người dùng tham gia các tour
di sản, thực hiện nhiệm vụ tại từng điểm đến (POI), check-in xác thực vị trí,
tích lũy tiến độ và nhận phần thưởng.

## 2. Kiến trúc tổng thể
Năm microservice Java/Spring Boot sau một API Gateway, mỗi service một database
logic riêng trên cùng một instance SQL Server, không JOIN chéo DB, tham chiếu
bằng ID dạng chuỗi, giao tiếp nội bộ qua API `/internal/v1/...`:

| Service | Cổng | DB | Phụ trách |
|---|---|---|---|
| Gateway tích hợp Auth | gateway:8080 | HQ_Auth | Hoàng Nguyễn Phi Hùng, hạ tầng chung |
| POI Content | 8081 | HQ_POIContent | Kim Hải Long |
| Tour & Quest | 8082 | HQ_TourQuest | Nguyễn Quang Huy |
| Progress | 8083 | heritage_progress | Đào Danh Huy |
| Check-in Verification | checkin:8080 | HQ_CheckIn | Hoàng Nguyễn Phi Hùng |
| Reward | 8085 | HQ_Reward | Hoàng Tùng Lâm |

Bảng trên mô tả bản tích hợp. Thư mục `tour/` là bản thực hành độc lập dùng `heritage_tour`. Bản tích hợp chạy profile `tour` của module `catalog`.

## 3. Luồng nghiệp vụ chính
Admin tạo tour + nhiệm vụ (gắn POI, đặt thứ tự, điểm) rồi xuất bản → khách tham
gia tour → tới điểm đến và check-in → Check-in Service xác minh geofence (POI),
tour/quest/tham gia (Tour), rồi ghi tiến độ (Progress) → Progress mở khóa nội
dung và kích hoạt Reward.

## 4. Tour & Quest Service
Quản lý Tours, Quests, TourParticipants, liên kết tour–POI; API public cho khách,
API admin cho quản trị, API nội bộ verify/participant/quest-count cho Check-in và
Progress. Chi tiết xem `SRS.md` cùng thư mục và README của service.
