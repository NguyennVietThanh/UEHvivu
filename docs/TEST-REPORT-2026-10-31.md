# Báo cáo kiểm thử UEHvivu — 31/10/2026

## Kết quả

- Java/H2: **43/43 test đạt**, 0 lỗi, 0 bỏ qua.
- JavaScript báo giá: **3/3 test đạt**.
- Kiểm tra cú pháp `app.js`: đạt.
- Migration H2 từ V1 đến V9: đạt, dữ liệu snapshot cũ được giữ lại.

## Phạm vi đã kiểm thử

- Tài khoản: đăng ký, đăng nhập, giới hạn đăng nhập sai, hồ sơ, đổi mật khẩu, đường dẫn quay lại an toàn.
- Danh mục: tìm kiếm, lọc, phân trang, chi tiết dịch vụ, điểm đến và định dạng hiển thị.
- Báo giá: tour, combo, xe, phòng nhiều đêm, giá theo đêm, trẻ em, em bé và hết chỗ.
- Đặt dịch vụ: tạo đơn, idempotency, giỏ nhiều dịch vụ, hành khách, giữ và trả tồn chỗ.
- Thanh toán: thành công, thất bại, thử lại, thanh toán trễ, hủy, hoàn tiền và hoàn tất.
- Đồng thời: nhiều khách tranh chỗ, các offer dùng chung tồn kho, rollback khi một thành phần hết chỗ.
- Quản trị: CRUD dịch vụ, tài nguyên, bài viết, FAQ, thành phần tour, lịch trình, tồn kho và giá phòng.
- Phân quyền: khách/chủ đơn/quản trị, CSRF, API chưa đăng nhập và truy cập đơn của người khác.
- Ngoại lệ và validation: JSON lồng nhau, ngày/giá sai, trường bắt buộc, lỗi theo từng trường.
- Tiện ích: parser nội dung, slug tiếng Việt, định dạng tiền/ngày/giờ, trạng thái và phân trang giới hạn.

## Giới hạn còn lại

- Chưa có phần trăm line/branch coverage: môi trường không tải được JaCoCo từ Maven Central.
- Bộ SQL Server integration có sẵn nhưng chưa chạy được trong phiên này do PowerShell không khởi tạo được `System.Data.SqlClient`; H2 không thay thế hoàn toàn SQL Server.
- Không thể chứng minh phần mềm tuyệt đối không có lỗi; kết quả chỉ xác nhận các luồng và trường hợp đã mô tả ở trên.
