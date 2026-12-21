# Trạng thái triển khai

Cập nhật: 21/12/2026.

## Đã có

- Trang chủ, bộ lọc danh mục, trang chi tiết và báo giá qua API. Dữ liệu mẫu có 44 dịch vụ ở 13 điểm đến.
- Tour, xe, phòng riêng; combo cấu hình nhiều thành phần dùng chung tồn với dịch vụ riêng.
- Giỏ tối đa 10 dịch vụ trong một đơn. Combo và dịch vụ riêng dùng chung tồn; tính tổng nhu cầu trước khi giữ chỗ. Mỗi dòng lưu giá và ngày riêng.
- Đăng ký, đăng nhập session, logout POST, CSRF, CUSTOMER/STAFF/ADMIN và kiểm tra chủ sở hữu đơn.
- Giữ chỗ 15 phút, khóa tồn theo thứ tự, rollback toàn bộ nếu thiếu thành phần, hết hạn giải phóng đúng một lần.
- Giá combo: tour + xe theo khách, cộng giá phòng × số phòng × số đêm, rồi giảm giá. Phòng đôi tối đa 2 khách.
- Đơn lưu giá, số đêm, chính sách tại lúc đặt. Chống tạo trùng theo request key.
- Thanh toán mô phỏng thành công/thất bại, retry, chống event trùng, từ chối xác nhận khi hết hạn.
- Hủy đơn trước ngày đi, ghi nhận yêu cầu hoàn tiền, admin xác nhận hoàn tiền và hoàn tất dịch vụ.
- Admin thêm/sửa/ngừng bán dịch vụ, chỉnh thành phần, cập nhật công suất theo ngày và xem/xử lý đơn.
- Admin tìm đơn theo mã, tên, email, điện thoại; lọc trạng thái đơn/thanh toán và khoảng ngày đi; phân trang trong database; đơn mẫu ẩn mặc định; bộ lọc giữ trên URL.
- Phòng lẻ chọn ngày nhận và trả phòng (1–14 đêm), kiểm tra chỗ từng đêm, giá cộng theo từng đêm. Admin đặt giá riêng theo thứ trong tuần (ví dụ tối thứ Sáu, thứ Bảy) ở tab "Lịch & tồn chỗ"; giá này áp dụng cho cả phần phòng trong combo. Dữ liệu mẫu của database mới có giá tối thứ Sáu và thứ Bảy +20% (giả định, sửa được).
- Phân trang trong database cho Khám phá (12/trang), Cẩm nang (9), Chuyến đi của tôi (10) và các bảng admin: đơn, dịch vụ, tài nguyên, bài viết, FAQ, giá theo đêm (15). Liên kết giữ bộ lọc; số trang sai hoặc vượt quá tự về trang hợp lệ.
- Người lớn, trẻ em 2–11 tuổi và em bé dưới 2 tuổi: trẻ em tính 75%, em bé miễn phí giá tour/xe (mặc định, admin sửa theo từng dịch vụ); trẻ em chiếm ghế và tính sức chứa phòng, em bé thì không. Bắt buộc nhập họ tên và nhóm tuổi từng hành khách khi đặt.
- Tài khoản: trang hồ sơ (tên, số điện thoại điền sẵn khi đặt), đổi mật khẩu cần mật khẩu hiện tại, chặn tạm sau nhiều lần đăng nhập sai.
- Admin quản lý bài viết cẩm nang (nháp/xuất bản) và FAQ ở tab "Nội dung"; trang `/blog`, `/blog/{slug}`, `/faq` lấy từ database.
- Giao diện điện thoại: thanh đặt nhanh trên trang dịch vụ, nút thanh toán đưa lên đầu trang đơn; đăng nhập/đăng ký từ trang dịch vụ quay lại đúng trang đó.
- Trang chính sách, giới thiệu và liên hệ dạng nội dung tĩnh.
- Đặt không cần tài khoản: tra cứu đơn bằng mã đơn, số điện thoại và mã truy cập (nếu có); giới hạn số lần thao tác; kiểm tra Cloudflare Turnstile khi được cấu hình.
- Email xác nhận tài khoản, quên mật khẩu và thông tin đơn, khi SMTP được cấu hình.
- Đánh giá của khách đã đi, quản trị viên có thể ẩn hoặc hiện; chat và yêu cầu hỗ trợ.
- Vai trò nhân viên chăm sóc khách hàng, ghi chú nội bộ, khóa tài khoản, nhật ký thao tác quản trị, xuất đơn ra CSV.
- Chuyển khoản qua mã VietQR, quản trị viên đối soát thủ công.
- Tự xóa dữ liệu cá nhân của đơn khách vãng lai sau thời hạn lưu trữ (mặc định 24 tháng).

## Chưa có

- Cổng thanh toán MoMo/VNPay có ký callback. Chưa có tài khoản đối tác nên không khẳng định đã tích hợp.
- Webhook hoặc xác thực giao dịch ngân hàng tự động.
- SMS, voucher, xuất vé PDF và báo cáo tài chính.
- Kết nối tồn trực tiếp với nhà cung cấp; hợp đồng và ảnh của đối tác thật.
- Giám sát hệ thống và rà soát chính sách chính thức trước khi vận hành thật.

## Xác minh

Xem [VALIDATION.md](VALIDATION.md). H2 ở chế độ tương thích không thay thế kiểm thử trên SQL Server.
