# Chạy năm dịch vụ trên Internet

## Quyết định cho buổi bảo vệ

Ngày 21/12/2026, nhóm dùng Docker cho phần đánh giá kiến trúc. [Website công khai](https://hanoi.heritagequest-vn.workers.dev) chạy một Worker và D1 để trình diễn luồng người chơi. Dữ liệu hai môi trường độc lập. Không dùng URL của Worker làm bằng chứng về năm tiến trình Java, độ trễ liên dịch vụ hay cơ chế gửi lại của Docker.

## Điều kiện để giữ nguyên công nghệ

Cần máy Linux x86-64 có Docker Compose, ổ đĩa bền vững, đường HTTPS và đủ bộ nhớ cho SQL Server, năm JVM nghiệp vụ, Gateway và web. [Microsoft](https://learn.microsoft.com/sql/linux/quickstart-install-connect-docker) yêu cầu tối thiểu 2 GB RAM cho SQL Server trên Linux và hỗ trợ container trên CPU Intel hoặc AMD x86-64. Phải dự trù thêm RAM cho các JVM và đo lại dưới tải. SQL Server dùng chung là điểm lỗi chung dù mỗi dịch vụ có database riêng.

| Lựa chọn đã kiểm tra | Kết luận với cấu hình hiện hành |
|---|---|
| [Cloudflare Containers](https://developers.cloudflare.com/containers/platform/pricing/) | Thuộc Workers Paid. Giữ nguyên Workers Free cho demo, không bật billing. |
| [Oracle Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm) | Máy E2.1.Micro có 1 GB mỗi máy. A1 dùng ARM, không phù hợp image SQL Server x86-64. Máy nhàn rỗi có thể bị thu hồi. |
| [Google Cloud Free Tier](https://docs.cloud.google.com/free/docs/free-cloud-features) | Chỉ một [e2-micro](https://docs.cloud.google.com/compute/docs/general-purpose-machines) với 1 GB RAM trong phạm vi miễn phí, không đủ chạy SQL Server. |
| Máy chủ phòng lab của trường | Khả thi nếu trường cấp máy x86-64 đủ tài nguyên, mạng và quyền vận hành. Chưa có máy chủ đã xác nhận trong phạm vi dự án. |

Trong các phương án đã đối chiếu, chưa có máy chủ miễn phí sẵn dùng để chạy liên tục toàn bộ stack. Không tự đăng ký dịch vụ, đưa dữ liệu sinh viên lên môi trường khác hay mở cổng máy cá nhân. Xác minh lại hạn mức ở thời điểm triển khai.

## Khi có máy chủ phù hợp

1. Dùng bản mã đã kiểm tra, cấp tên miền và HTTPS, tạo tệp bí mật riêng theo [hướng dẫn vận hành](operations.md). Chọn project mới và volume mới. Dùng lớp cấu hình `compose.production.yaml`, SQL Server Express, dữ liệu ban đầu trống và xác thực phiên bắt buộc.
2. Kiểm tra cấu hình bằng `docker @dc config --quiet` và `docker @dc config --services` theo biến `$dc` trong hướng dẫn. Xác nhận đủ năm dịch vụ và Gateway. Chỉ cho proxy HTTPS tiếp nhận lưu lượng công khai. Đóng cổng SQL và các API nội bộ.
3. Trên môi trường thử, nhập bộ dữ liệu mẫu đã duyệt, kiểm tra năm API qua Gateway và kiểm tra khôi phục bản sao SQL. Trên môi trường công khai, kiểm tra đọc danh mục, phiên không đăng nhập và quyền quản trị. Chỉ chạy thử ghi bằng dữ liệu tổng hợp trên môi trường thử.
4. Lưu mã image, mã nguồn và bản sao SQL trước mỗi đợt cập nhật. Nếu bản mới lỗi, phục hồi image trước bằng Compose và kiểm tra lại. Không phục hồi chồng lên database đang hoạt động. Không đồng bộ tự động SQL với D1.
