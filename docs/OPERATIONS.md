# Hướng dẫn vận hành

Các script dưới đây dành cho Windows và PowerShell.

## Chạy với SQL Server

Mở PowerShell tại thư mục dự án. `THANH` là tên máy chủ SQL Server mặc định trong các script; thay bằng tên máy của bạn qua `-Server`:

```powershell
.\build.ps1
.\run-sqlserver.ps1 -Server THANH -User sa -TrustLocalCertificate -Seed -SimulatePayments
```

Script hỏi mật khẩu SQL Server bằng nhập ẩn và mật khẩu admin ban đầu (ít nhất 12 ký tự), không ghi vào source. Script tạo database UEHvivu nếu chưa có; Flyway tạo các bảng khi ứng dụng chạy. Không xóa database hiện có. `-TrustLocalCertificate` chỉ dành cho SQL Server cục bộ dùng chứng chỉ tự ký. Khi dùng chứng chỉ tin cậy, bỏ cờ này. `-Seed` nạp dữ liệu mẫu nếu database chưa có dịch vụ. Tài khoản admin là `admin@uehvivu.vn`. Mật khẩu admin chỉ dùng khi khởi tạo tài khoản lần đầu, không tự đổi mật khẩu tài khoản đã tồn tại.

Đường dẫn: http://localhost:8080. Cổng SQL Server mặc định 1433. Có thể dùng `-Port` để thay đổi. Mặc định app chỉ lắng nghe loopback; cấu hình APP_BIND và HTTPS phù hợp nếu triển khai lên máy chủ.

`-SimulatePayments` bật thanh toán **mô phỏng**, không phải sandbox MoMo/VNPay. Không cung cấp hoặc lưu khóa cổng thanh toán vì chưa có tài khoản đối tác. Môi trường mặc định không bật mô phỏng; admin có thể xác nhận đối soát thủ công.

Chạy bằng CMD và cách kiểm tra trong SSMS: [SQLSERVER-THANH.md](SQLSERVER-THANH.md).

## Cấu hình trong .env

Sao chép `.env.example` thành `.env` ở thư mục dự án rồi điền giá trị. File `.env` không được đưa lên Git. Các biến mail, Turnstile, địa chỉ công khai và database đã có sẵn trong file mẫu. Các biến tùy chọn khác:

| Biến | Tác dụng |
|---|---|
| `APP_BANK_TRANSFER_BANK_ID`, `APP_BANK_TRANSFER_ACCOUNT_NUMBER`, `APP_BANK_TRANSFER_ACCOUNT_NAME` | Tài khoản nhận chuyển khoản qua VietQR. Để trống thì không nhận chuyển khoản, xem [BANK-TRANSFER.md](../BANK-TRANSFER.md). |
| `APP_SUPPORT_ZALO_URL` | Link Zalo hỗ trợ, dạng `https://zalo.me/...`. Để trống thì ẩn nút Zalo. |

## Demo không cần SQL Server

```powershell
.\run-demo.ps1
```

Profile `demo` dùng H2 file tại `.data/`, không phải SQL Server. Admin lần đầu: `admin@uehvivu.vn` / `DemoAdmin!2026`. Khách tự đăng ký. Dữ liệu tồn tại sau khi khởi động lại. Profile mặc định vẫn là `sqlserver`, không tự chuyển sang H2 khi SQL lỗi.

## Build và kiểm thử

`build.ps1` tìm Java 21, tải Maven 3.9.9 nếu thiếu, chạy kiểm thử và đóng gói `target/uehvivu-1.0.0.jar`. Thư viện Maven lưu trong `.tools/repository`. Có thể dùng Maven IDE thông thường với pom.xml. Test chạy H2 ở chế độ tương thích MSSQL và **không thay thế kiểm thử trên SQL Server**.

Kiểm thử trên SQL Server thật: `.\test-sqlserver.ps1` (mặc định `localhost:1433`, Windows Authentication, không hỏi mật khẩu). Script tạo database riêng `UEHvivu_test`, tải `mssql-jdbc_auth` của Microsoft vào `.tools/native` (kiểm tra mã băm và chữ ký) và chỉ chạy nhóm test `sqlserver`. Database `UEHvivu` không bị đụng tới. Kết quả xem [VALIDATION.md](VALIDATION.md).

## Sao lưu và quay lại

Sao lưu: `powershell -ExecutionPolicy Bypass -File .\backup.ps1` (Windows Authentication, không hỏi mật khẩu). Mỗi lần tạo thư mục `D:\App\UEHvivu-backups\<ngày_giờ>` gồm `ma-nguon.zip`, file jar đang dùng, `UEHvivu.bak` (COPY_ONLY, có checksum) và `KHOI-PHUC.txt` hướng dẫn quay lại. Script khôi phục thử bản backup vào database tạm, so số dòng với `UEHvivu` rồi xóa database tạm. Nên chạy trước mỗi lần build bản mới.

Quay lại database: tắt website rồi chạy `.\restore-sqlserver.ps1 -BackupFile "<thư mục backup>\UEHvivu.bak"` và gõ `KHOI PHUC` để xác nhận. Script sao lưu dữ liệu hiện tại vào `D:\App\UEHvivu-backups\truoc-khoi-phuc` trước khi ghi đè.
