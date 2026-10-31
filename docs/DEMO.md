# Kịch bản trình bày

1. Chạy demo hoặc SQL Server, mở trang chủ và bộ lọc ba điểm đến.
2. Đăng ký tài khoản khách, đăng nhập. Chọn combo Đà Lạt, ngày trong lịch mẫu, 2 khách và 1 phòng.
3. Xem giá cơ sở, tiền phòng, ưu đãi và thành phần còn chỗ. Đổi thành 3 khách/1 phòng để thấy kiểm tra sức chứa; đổi 2 phòng để hợp lệ.
4. Nhập tên, điện thoại, đồng ý chính sách. Tạo đơn và kiểm tra mã đơn, giá chụp tại thời điểm đặt, hạn giữ chỗ.
5. Mô phỏng thất bại; đơn vẫn chờ. Mô phỏng thành công; đơn xác nhận. Không có giao dịch tiền thật.
6. Mở Chuyến đi của tôi, hủy trước ngày đi. Đơn chuyển đã hủy và chờ đối soát hoàn tiền.
7. Admin đăng nhập, xem đơn và ghi nhận đã hoàn tiền. Xem lịch tồn và cập nhật công suất.
8. Thêm hoặc sửa dịch vụ; cấu hình thành phần và công suất. Kiểm tra dịch vụ trên giao diện khách.

Đối với SQL Server: cần nhập mật khẩu cục bộ bằng run-sqlserver.ps1. SQL Server phải bật TCP/IP và cổng đúng. Profile demo dùng H2; không trình bày H2 là SQL Server.

## Giỏ nhiều dịch vụ và quản lý tài nguyên

- Từ trang chi tiết, chọn lịch và bấm Thêm vào giỏ dịch vụ. Có thể thêm nhiều loại dịch vụ hoặc ngày khác nhau, tối đa 10 dòng.
- Mở Giỏ dịch vụ, sửa ngày/số khách/số phòng hoặc bỏ dòng. Báo giá kiểm tra tổng tồn của cả giỏ.
- Đăng nhập, nhập liên hệ, xác nhận chính sách; toàn giỏ được giữ nguyên tử trong một đơn. Chi tiết đơn hiển thị từng dòng và giá đã chốt.
- Admin > Tài nguyên: tạo loại phòng/tour/chuyến xe; sau đó Lịch & tồn chỗ mở lịch tối đa 95 ngày. Gắn tài nguyên vào thành phần dịch vụ và kiểm tra lại báo giá.
