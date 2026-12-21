# Kết quả xác minh

## Lần chạy ngày 21 tháng 12 năm 2026

88 kiểm thử trên H2: 0 failure, 0 error, 0 skipped. Nhóm kiểm thử SQL Server không chạy trong lần này; kết quả gần nhất của nhóm đó ở bên dưới.

## Lần chạy ngày 30 tháng 10 năm 2026

- Java 21, Spring Boot 3.5.16; Maven package BUILD SUCCESS.
- 33 kiểm thử, 0 failure, 0 error, 0 skipped (29 nghiệp vụ/MVC/API, 1 migration, 3 PageNav).
- Phân trang: 15 tour khớp từ khóa → trang 1 có 12 thẻ, trang 2 có 3, `page=99` về trang cuối, `page=abc` về trang 1, liên kết trang 2 giữ từ khóa; Chuyến đi của tôi 11 đơn → 10 + 1; Cẩm nang 9 bài mỗi trang; API admin trả đúng số dòng theo `size`, vượt trang trả trang cuối, `size` > 50 trả 400.
- Trẻ em và em bé: 2 người lớn + 1 trẻ em + 1 em bé = 100.000×2 + 75.000 + 0 = 275.000 ₫; em bé không chiếm ghế (3/3 chỗ); không có người lớn hoặc em bé nhiều hơn người lớn trả 400; danh sách hành khách thiếu hoặc sai nhóm tuổi trả 400 và không giữ chỗ; trang đơn hiện tên hành khách; admin đổi tỷ lệ 50%/10% thì báo giá đổi (260.000 ₫); thiếu tỷ lệ khi lưu dịch vụ trả 400.
- Tài khoản: sửa hồ sơ, số điện thoại sai bị từ chối, số điện thoại điền sẵn vào form đặt; đổi mật khẩu từ chối mật khẩu hiện tại sai, nhập lại không khớp, mật khẩu ngắn, mật khẩu trùng cũ; sau khi đổi, mật khẩu mới đăng nhập được, mật khẩu cũ thì không.
- Đăng nhập sai 5 lần từ một IP: lần thứ 6 với mật khẩu đúng vẫn bị chặn (`/login?locked`, giữ `next`); chủ tài khoản đăng nhập từ IP khác bình thường.
- Nội dung: FAQ và bài cẩm nang cũ được chuyển nguyên vào database (V5); bản nháp trả 404; xuất bản thì hiện; `<script>` trong bài hiển thị thành chữ; đường dẫn tự tạo từ tiêu đề tiếng Việt, trùng trả 409, sai trả 400; FAQ theo thứ tự, ẩn được, xóa được; khách bị 403.
- Phòng nhiều đêm: ở 3 đêm kiểm tra và giữ đủ cả 3 đêm; thiếu lịch một đêm trả 409; một đêm hết chỗ thì không nhận đơn và không giữ đêm nào; 0 đêm hoặc quá 14 đêm trả 400; ngày trả phòng với dịch vụ không phải phòng trả 400. Tổng tiền cộng từng đêm (500.000 + 800.000 giá riêng + 500.000 = 1.800.000). Dòng đơn lưu số đêm và ngày trả phòng.
- Combo: phần phòng dùng giá riêng theo đêm; số đêm vẫn theo gói.
- Admin đặt/xóa giá riêng theo thứ trong tuần; chỉ tài nguyên phòng; khoảng tối đa 95 ngày; khách bị 403.
- Admin tìm đơn: phân trang trong database, lọc trạng thái/thanh toán/khoảng ngày, tìm mã đơn và email không phân biệt hoa thường, `%` `_` `[ ]` là ký tự thường, ẩn đơn mẫu mặc định, 400 khi giá trị lọc sai, 403 với khách.
- Đăng nhập/đăng ký quay lại trang trước chỉ với đường dẫn nội bộ; `//host`, `/\host`, URL tuyệt đối bị bỏ qua.
- Kiểm tra cú pháp JavaScript bằng node --check: đạt.
- Giữ chỗ và hủy đúng một lần; tạo đơn idempotent; thanh toán lặp/thất bại/đến muộn; rollback khi thiếu thành phần; hai tài khoản mua hai offer chia sẻ chỗ cuối; quyền chủ đơn/admin và CSRF.
- Giỏ nhiều dòng cộng tổng nhu cầu tồn, lưu snapshot từng dòng và tạo một đơn; validation từng selection lồng nhau.
- Admin tạo tài nguyên, không đổi loại/điểm đến đã định nghĩa; mở lịch theo khoảng ngày, rollback khi một ngày không đủ công suất.
- Flyway V1 → V2 giữ giá và nội dung snapshot của đơn cũ, thêm booking_items. V3 thêm room_rates và điền booking_items.end_date = ngày bắt đầu + số đêm cho đơn cũ. Không sửa V1, V2 đã áp dụng.
- Các template trang công khai, giỏ, chi tiết dịch vụ, admin, danh sách/chi tiết đơn render thành công qua MockMvc.

## Kiểm thử trên SQL Server thật (THANH, SQL Server 2022 Developer)

Chạy bằng `.\test-sqlserver.ps1`: Windows Authentication, database riêng `UEHvivu_test` (xóa sạch và migrate lại mỗi lần chạy; code từ chối xóa database không có đuôi `_test`). Database vận hành `UEHvivu` không bị đụng tới.

- 33 kiểm thử, 0 failure, 0 error, 0 skipped. Migration V1 → V6 chạy trên SQL Server (V6 trên database đã có dữ liệu: cột mới nhận giá trị mặc định); nội dung tiếng Việt (NVARCHAR) đọc lại đúng.
- Toàn bộ 27 kiểm thử nghiệp vụ/MVC/API ở trên chạy lại trên SQL Server, kể cả kiểm tra schema của Hibernate (`ddl-auto: validate`), truy vấn tìm đơn của admin, phòng nhiều đêm và giá theo đêm.
- Migration V1 → V3 (có `GO`) chạy trên SQL Server; script dữ liệu mẫu cập nhật cột `end_date` và vẫn chạy lại được.
- 10 khách đồng thời tranh 3 chỗ cuối qua hai dịch vụ dùng chung tài nguyên: đúng 3 đơn thành công, `reserved` = tổng phân bổ = 3.
- Thanh toán đến muộn chạy đồng thời với hết hạn (10 vòng): luôn EXPIRED, không ghi nhận tiền, trả chỗ đúng một lần.
- Thanh toán trước hạn chạy đồng thời với tác vụ hết hạn (5 vòng): luôn CONFIRMED, giữ nguyên chỗ.
- Hủy đơn chạy đồng thời với thanh toán (5 vòng): luôn CANCELLED, trả chỗ đúng một lần, có tiền thì chuyển REFUND_REQUESTED.
- Giỏ gồm combo + tour dùng chung tài nguyên tour: giữ đúng tổng 5 chỗ, tổng đơn bằng tổng các dòng, hủy trả đủ.
- Migration V1 → V2 trên database đã có đơn cũ: không mất giá và snapshot. Script `database/seed-10-per-table.sql` chạy hai lần không thêm trùng; tồn chỗ và tổng tiền khớp.
- Kiểm chứng độ nhạy: bỏ tạm khóa tồn trong `BookingService` thì kiểm thử 10 khách thất bại (6 đơn cho 3 chỗ). Đã khôi phục code.

Kiểm tra thủ công trên website chạy SQL Server (cổng 8082): đăng ký, đăng nhập, báo giá combo đúng công thức, giữ chỗ, chống tạo trùng, thanh toán mô phỏng không ghi nhận hai lần, giỏ hai dịch vụ, chặn xem đơn người khác, chặn API admin, chặn CSRF sai, hủy trả đủ chỗ: 31/31 đạt. Truy vấn đối soát trên `UEHvivu`: không ngày nào bán vượt công suất, `reserved` khớp phân bổ, tổng đơn khớp các dòng.

## Giới hạn xác minh

Không khẳng định đã tích hợp MoMo/VNPay; thanh toán vẫn là mô phỏng. Chưa quan sát tác vụ hết hạn 15 phút theo thời gian thực trên website (đã kiểm thử bằng cách đặt hạn giữ chỗ về quá khứ).

## Kiểm tra giao diện bằng trình duyệt

Chrome headless (puppeteer-core) chạy trọn hành trình trên bản nối SQL Server, ở 1366px và 390px (điện thoại), mỗi khổ 31 bước: trang công khai, 404, báo giá, thêm giỏ, đăng ký từ trang dịch vụ rồi quay lại đúng trang đó, đặt từ giỏ, thanh toán mô phỏng, đơn của tôi, giỏ trống, đặt phòng rồi hủy, admin tìm/lọc/tải lại giữ bộ lọc và các tab. Không lỗi JavaScript, không tràn ngang, không ảnh hỏng; chụp màn hình từng bước và xem trực tiếp.

Đã sửa sau khi xem: thanh đầu trang điện thoại bị gãy dòng; khung đặt chỗ nằm cuối trang chi tiết (thêm thanh đặt nhanh cố định, tự ẩn khi thấy form); nút thanh toán/hủy nằm cuối trang đơn (đưa lên đầu trên điện thoại); giá snapshot dạng `3080000.00 VND`; dòng "Ưu đãi -0 ₫"; giỏ trống chỉ có dòng chữ; đăng nhập từ trang dịch vụ bị đưa về trang chủ; bảng đơn admin bị cắt cột trên điện thoại. Lỗi 500 khi mở danh sách đơn admin không có bộ lọc trên SQL Server (tham số null được gửi dạng varbinary) phát hiện qua trình duyệt, đã sửa và thêm kiểm thử.

Bước 6 trên trình duyệt (cả hai khổ): nhận phòng thứ Sáu, trả thứ Hai → "Tổng 3 đêm" = 780.000 + 780.000 (giá cuối tuần mẫu) + 650.000 = 2.210.000 ₫, chi tiết hiện giá từng đêm; đổi ngày nhận thì ngày trả tự dời; 15 đêm báo lỗi rõ ràng; giỏ hiện "· 3 đêm"; đơn hiện "06/11/2026 → 09/11/2026 · 3 đêm" và tồn giảm cả 3 đêm; admin đặt giá Chủ nhật 600.000 thì báo giá kế tiếp dùng ngay (2.160.000 ₫). Hành trình 31 bước chạy lại không lỗi. Đã sửa bố cục form giá theo đêm bị bóp trên máy tính và lệch trên điện thoại.

## Chạy bản mới

Dừng phiên chạy cũ bằng Ctrl+C trước khi build để tránh khóa JAR. Chạy `.\build.ps1` rồi `.\run-demo.ps1`, hoặc `.\run-sqlserver.ps1 -Server THANH -User sa -TrustLocalCertificate -Seed -SimulatePayments`. Chỉ dùng TrustLocalCertificate cho SQL Server cục bộ có chứng chỉ tự ký. Không xóa database; Flyway nâng cấp tự động.
