# Tự đánh giá HeritageQuest · 21/12/2026

Chưa tìm thấy bản đề hoặc rubric chính thức trong repo. Nhóm dùng thang tham khảo do người giao nhiệm vụ cung cấp và đối chiếu [phân công](acceptance.md) cùng [đặc tả](requirements.md). Điểm là ước lượng cho bản **Docker**. Giảng viên quyết định điểm chính thức.

## Phạm vi và các vòng kiểm tra

- Yêu cầu đã xác nhận là năm dịch vụ nghiệp vụ tương ứng năm thành viên. Nhóm dùng hành trình qua năm dịch vụ, phân quyền, tính toàn vẹn dữ liệu và API có thể kiểm tra làm tiêu chí nghiệm thu nội bộ.
- Auth trong Gateway, web, SQL Server, chế độ khách và mô phỏng hỗ trợ trình diễn. Bằng chứng phục hồi, thử mất phản hồi và trải nghiệm bàn phím có thể là điểm cộng. Không giả định Internet 24/7, Kubernetes hay thanh toán là yêu cầu môn học.
- Điểm đầu ghi tại lần kiểm toán nội bộ. Vòng 1 tập trung vào dịch vụ độc lập, hợp đồng, đối chiếu kết quả và khả năng tái hiện trên QA. Vòng 2 xử lý giao diện tìm kiếm, vùng chạm, tài liệu và diễn tập. Cột cuối chỉ ghi nhận những gì đã kiểm tra được.

| Tiêu chí | Đầu | Vòng 1 | Cuối | Tối đa | Bằng chứng và lý do còn trừ điểm | Ưu tiên tiếp theo |
|---|---:|---:|---:|---:|---|---|
| Đáp ứng đề | 1,80 | 1,85 | 1,85 | 2 | [Năm người và năm API](defense.md), chưa có mẫu nộp chính thức | P1 đối chiếu ngay khi có đề |
| Nghiệp vụ | 1,80 | 1,90 | 1,90 | 2 | [Hành trình](../scripts/test-journey.ps1) xác nhận thứ tự, từng tuyến, 9 biên nhận, 410 điểm, 3 huy hiệu. Mẫu GPS do test cung cấp | P2 thử tại điểm thực |
| Kiến trúc | 1,40 | 1,45 | 1,45 | 1,5 | [Kiểm tra cô lập](../scripts/test-independence.ps1) ngắt từng dịch vụ. Một SQL Server chung có thể làm cả hệ thống gián đoạn | P2 giải thích ảnh hưởng khi SQL dừng |
| Database | 0,90 | 0,90 | 0,90 | 1 | [Sao lưu và phục hồi](../scripts/database.ps1) khớp dữ liệu. Quyền SQL tách riêng. Chưa đo trên tập dữ liệu lớn | P3 diễn tập phục hồi trên máy thứ hai |
| UI/UX | 0,80 | 0,80 | 0,90 | 1 | [Tìm và xóa lọc](../scripts/test-navigation.cjs), bàn phím, giảm chuyển động, liên kết chân trang cao 44 px. Chưa thử điện thoại thật | P2 thử màn hình nhỏ với GPS thật |
| Mã nguồn | 0,60 | 0,65 | 0,70 | 0,75 | [POI](../poi) và [Tour](../tour) build độc lập. [Kiểm tra hợp đồng](../scripts/check-contracts.cjs) bắt sai chủ sở hữu. Bản Workers vẫn có logic riêng | P3 đối chiếu mỗi khi thay đổi API |
| Kiểm thử | 0,65 | 0,70 | 0,70 | 0,75 | [106 ca Java và các ca tích hợp](acceptance.md), thử gửi lại và ngắt dịch vụ. CI chưa chạy cả stack SQL | P2 chạy bộ Docker trước mỗi lần nộp |
| Bảo mật cơ bản | 0,45 | 0,45 | 0,45 | 0,5 | [Auth](auth.md), phân quyền, thu hồi phiên, 30 lượt từ chối truy cập chéo DB. Chưa xác minh email | P3 giải thích giới hạn danh tính |
| Demo | 0,40 | 0,40 | 0,45 | 0,5 | [Kịch bản](../DEMO_GUIDE.md) có bản dự phòng. [Internet](hosting.md) chỉ trình diễn Workers/D1 | P2 diễn tập tại lớp với năm người |
| **Tổng** | **8,80** | **9,10** | **9,30** | **10** | Không có tiêu chí nào giảm trong bộ thử đã chạy | |

## Những vấn đề đã xử lý

| Góc nhìn | Vấn đề phát hiện | Thay đổi và cách kiểm tra |
|---|---|---|
| Giảng viên | P1 Hai dịch vụ từng dùng cùng nguồn và chọn bằng profile, khó chứng minh quyền sở hữu | Build theo thư mục riêng, kiểm tra 5 image, 36 cặp quyền SQL, ngắt từng dịch vụ trên QA |
| Kỹ sư | P1 Ngắt Reward nhầm môi trường có thể làm gián đoạn demo. Chỉ kiểm tổng điểm có thể bỏ sót sai điểm từng tour | Giới hạn project và volume QA, đối chiếu từng tour, kiểm tra khóa chống trùng và huy hiệu |
| Người dùng | P2 Danh sách trống vẫn báo tổng số, liên kết khó chạm | Đếm kết quả trên tổng số, nút xóa lọc trả focus về tìm kiếm, kiểm tra ba trình duyệt và đo vùng chạm |
| Người trình bày | P2 Dễ dùng nhầm bản Worker để chứng minh kiến trúc, nhầm mô phỏng với check-in thật | Tách nguồn minh chứng, hướng dẫn 10 phút và 10 câu hỏi theo vai trò |
| Người bảo trì | P3 Bộ API có thể đúng số lượng nhưng thuộc sai module | Kiểm tra mỗi phương thức, đường dẫn, tham chiếu và module của 5 OpenAPI, chạy collection trên SQL thử |

Chưa quan sát lỗi P0 còn mở trong các ca đã chạy. Ưu tiên một buổi diễn tập với máy chiếu, điện thoại thật và mạng tại lớp trước khi thêm hiệu ứng P4. Phân biệt 503 chủ động tạo trong QA với lỗi phát sinh khi dùng bình thường.
