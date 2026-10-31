# Chạy UEHvivu trên SQL Server THANH

## CMD

Dừng bản demo đang chạy bằng Ctrl+C. Mở CMD và chạy:

```bat
cd /d D:\App\UEHvivu
run-sqlserver.cmd --trust-local-certificate
```

Cờ `--trust-local-certificate` dành cho chứng chỉ tự ký trên SQL Server cục bộ THANH. Kết nối vẫn mã hóa; không dùng cờ này cho máy chủ công khai. Nếu đã có chứng chỉ tin cậy, bỏ cờ.

1. Nhập mật khẩu `sa` giống khi đăng nhập SSMS. Ký tự không hiển thị. Nhấn Enter.
2. Nếu tài khoản admin website chưa tồn tại, tạo mật khẩu ít nhất 12 ký tự và nhập lại để xác nhận. Đây là mật khẩu website, không thay đổi mật khẩu `sa`.
3. Công cụ tạo database UEHvivu nếu chưa có; không xóa database cũ. Flyway tạo/nâng cấp bảng và seed dữ liệu mẫu khi danh mục trống.
4. Khi có `Started UehvivuApplication`, mở http://localhost:8080.
5. Trong SSMS kết nối THANH, nhấp phải Databases → Refresh → UEHvivu → Tables.

Tài khoản quản trị website: `admin@uehvivu.vn`, mật khẩu vừa tạo. Nếu tài khoản đã tồn tại, mật khẩu cũ được giữ nguyên.

Mật khẩu chỉ được dùng trong bộ nhớ và môi trường tiến trình con, không lưu vào source hay command line. File CMD không cần thay đổi ExecutionPolicy của PowerShell. Thanh toán vẫn là mô phỏng; database sử dụng SQL Server thật. Dữ liệu H2 trước đó không tự chuyển sang SQL Server.

## Kiểm tra trong SSMS

Nếu cổng 8080 đang được sử dụng, chọn cổng khác mà không cần dừng chương trình đó:

```bat
run-sqlserver.cmd --trust-local-certificate --port 8082
```

Sau khi khởi động thành công, mở http://localhost:8082. Launcher kiểm tra cổng trước khi hỏi mật khẩu; không cần build lại ứng dụng cho thay đổi launcher này.

```sql
USE UEHvivu;
SELECT DB_NAME() AS database_name, @@SERVERNAME AS server_name;
SELECT name FROM sys.tables ORDER BY name;
SELECT COUNT(*) AS offers_count FROM dbo.offers;
SELECT COUNT(*) AS bookings_count FROM dbo.bookings;
```

Nếu đăng nhập thất bại, kiểm tra mật khẩu sa và chế độ SQL Server Authentication. Nếu cổng 8080 bận, dừng bản ứng dụng đang chạy trước đó. Nếu Flyway báo lỗi, giữ nguyên database và cung cấp nội dung lỗi đã che thông tin nhạy cảm để xử lý; không xóa bảng lịch sử migration.
