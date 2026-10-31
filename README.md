# UEHvivu

Website booking tour, xe, phòng và combo. Java 21 + Spring Boot 3.5.16 + MVC/Thymeleaf + REST API + SQL Server. Giao diện tiếng Việt, responsive.

## Chạy với SQL Server trên máy THANH

Mở PowerShell tại `D:\App\UEHvivu`:

```powershell
.\build.ps1
.\run-sqlserver.ps1 -Server THANH -User sa -TrustLocalCertificate -Seed -SimulatePayments
```

Script hỏi mật khẩu SQL Server bằng nhập ẩn và mật khẩu admin ban đầu (ít nhất 12 ký tự), không ghi vào source. Script tạo database UEHvivu nếu chưa có; Flyway tạo các bảng khi ứng dụng chạy. Không xóa database hiện có. `-TrustLocalCertificate` chỉ dành cho SQL Server cục bộ dùng chứng chỉ tự ký. Khi dùng chứng chỉ tin cậy, bỏ cờ này. `-Seed` nạp dữ liệu mẫu nếu database chưa có dịch vụ. Tài khoản admin là `admin@uehvivu.vn`. Mật khẩu admin chỉ dùng khi khởi tạo tài khoản lần đầu, không tự đổi mật khẩu tài khoản đã tồn tại.

Đường dẫn: http://localhost:8080. Cổng SQL Server mặc định 1433. Có thể dùng `-Port` để thay đổi. Mặc định app chỉ lắng nghe loopback; cấu hình APP_BIND và HTTPS phù hợp nếu triển khai lên máy chủ.

`-SimulatePayments` bật thanh toán **mô phỏng**, không phải sandbox MoMo/VNPay. Không cung cấp hoặc lưu khóa cổng thanh toán vì chưa có tài khoản đối tác. Môi trường mặc định không bật mô phỏng; admin có thể xác nhận đối soát thủ công.

## Xem demo không cần SQL Server

```powershell
.\run-demo.ps1
```

Profile `demo` dùng H2 file tại `.data/`, không phải SQL Server. Admin lần đầu: `admin@uehvivu.vn` / `DemoAdmin!2026`. Khách tự đăng ký. Dữ liệu tồn tại sau khi khởi động lại. Profile mặc định vẫn là `sqlserver`, không tự chuyển sang H2 khi SQL lỗi.

## Build và kiểm thử

`build.ps1` tìm Java 21, tải Maven 3.9.9 nếu thiếu, chạy kiểm thử và đóng gói `target/uehvivu-1.0.0.jar`. Thư viện Maven lưu trong `.tools/repository`. Có thể dùng Maven IDE thông thường với pom.xml. Test chạy H2 ở chế độ tương thích MSSQL và **không thay thế kiểm thử trên SQL Server**.

Kiểm thử trên SQL Server thật: `.\test-sqlserver.ps1` (mặc định `localhost:1433`, Windows Authentication, không hỏi mật khẩu). Script tạo database riêng `UEHvivu_test`, tải `mssql-jdbc_auth` của Microsoft vào `.tools/native` (kiểm tra mã băm và chữ ký) và chỉ chạy nhóm test `sqlserver`. Database `UEHvivu` không bị đụng tới. Kết quả xem `docs/VALIDATION.md`.

## Sao lưu và quay lại

Sao lưu: `powershell -ExecutionPolicy Bypass -File .\backup.ps1` (Windows Authentication, không hỏi mật khẩu). Mỗi lần tạo thư mục `D:\App\UEHvivu-backups\<ngày_giờ>` gồm `ma-nguon.zip`, file jar đang dùng, `UEHvivu.bak` (COPY_ONLY, có checksum) và `KHOI-PHUC.txt` hướng dẫn quay lại. Script khôi phục thử bản backup vào database tạm, so số dòng với `UEHvivu` rồi xóa database tạm. Nên chạy trước mỗi lần build bản mới.

Quay lại database: tắt website rồi chạy `.\restore-sqlserver.ps1 -BackupFile "<thư mục backup>\UEHvivu.bak"` và gõ `KHOI PHUC` để xác nhận. Script sao lưu dữ liệu hiện tại vào `D:\App\UEHvivu-backups\truoc-khoi-phuc` trước khi ghi đè.

## Chức năng đã có

- Trang chủ, bộ lọc danh mục, ba điểm đến, trang chi tiết và báo giá qua API.
- Tour, xe, phòng riêng; combo cấu hình nhiều thành phần dùng chung tồn với dịch vụ riêng.
- Giỏ tối đa 10 dịch vụ trong một đơn. Combo và dịch vụ riêng dùng chung tồn; tính tổng nhu cầu trước khi giữ chỗ. Mỗi dòng lưu giá và ngày riêng.
- Đăng ký, đăng nhập session, logout POST, CSRF, CUSTOMER/ADMIN và kiểm tra chủ sở hữu đơn.
- Giữ chỗ 15 phút, khóa tồn theo thứ tự, rollback toàn bộ nếu thiếu thành phần, hết hạn giải phóng đúng một lần.
- Giá combo: tour + xe theo khách, cộng giá phòng × số phòng × số đêm, rồi giảm giá. Phòng đôi tối đa 2 khách; không có giá trẻ em riêng trong phiên bản này.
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
- FAQ, chính sách, giới thiệu, liên hệ và bài cẩm nang dạng nội dung tĩnh.

## Kiến trúc

`web` chứa MVC/API Controller và DTO; `service` chứa nghiệp vụ; `repository` chứa JPA; `domain` chứa entity; `config` chứa security, seed và tác vụ hết hạn. Giao diện trong `resources/templates`, CSS/JS trong `resources/static`. Có migration riêng cho SQL Server và H2.

Xem `docs/ARCHITECTURE.md`, `docs/API.md`, `docs/DEMO.md` và `docs/IMPLEMENTATION_STATUS.md`.

## Phạm vi cần bổ sung trước vận hành thật

Tích hợp cổng thanh toán có ký callback, tài khoản đối tác, email xác nhận/quên mật khẩu, quản lý bài viết/FAQ qua admin, hồ sơ khách, phân loại tuổi và phụ thu nâng cao, lọc/ phân trang database ở quy mô lớn, ảnh và hợp đồng đối tác thực, monitoring/backup/HTTPS và rà soát chính sách chính thức. Dịch vụ, công suất và đối tác trong dữ liệu mẫu là giả định.

## Ảnh và font

Ảnh Unsplash minh họa phong cảnh, không khẳng định là ảnh thật của địa điểm/khách sạn: photo-1470770841072-f978cf4d019e; photo-1507525428034-b723cf961d3e; photo-1519046904884-53103b34b206. Ảnh được lưu cục bộ. Font Be Vietnam Pro và Playfair Display tải từ Google Fonts, có font hệ thống dự phòng. Logo SVG do dự án tạo.
