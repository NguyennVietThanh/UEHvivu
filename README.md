# UEHvivu: website đặt tour, xe, phòng và combo du lịch

Dự án cá nhân, là ứng dụng web full-stack viết bằng Java 21, Spring Boot và SQL Server: từ tìm dịch vụ, báo giá, giữ chỗ, thanh toán (mô phỏng) đến trang quản trị.

> *A travel booking web app built with Spring Boot and SQL Server, with concurrency-safe seat reservation.*

![Trang chủ UEHvivu](docs/images/home.jpg)

## Điểm kỹ thuật chính

- **Không bán vượt chỗ.** Combo và dịch vụ lẻ dùng chung tồn. Khi đặt, hệ thống khóa các dòng tồn theo thứ tự ID (pessimistic lock) trong một transaction; thiếu một thành phần thì hoàn tác toàn bộ đơn.
- **Không tạo đơn trùng.** Mỗi yêu cầu đặt có `requestKey`, gửi lại không sinh thêm đơn. Sự kiện thanh toán lặp cũng chỉ được xử lý một lần.
- **Tự trả chỗ khi hết hạn.** Đơn giữ chỗ 15 phút; tác vụ nền quét mỗi 30 giây và trả chỗ đúng một lần, kể cả khi thanh toán đến cùng lúc.
- **Bảo mật.** BCrypt, CSRF, Content Security Policy, phân quyền khách / nhân viên / quản trị, giới hạn đăng nhập sai. Token xác nhận email và đặt lại mật khẩu chỉ lưu dạng băm SHA-256.

## Chức năng

**Khách hàng**

- Tìm và lọc dịch vụ; báo giá theo ngày, số khách, trẻ em và em bé
- Giỏ tối đa 10 dịch vụ trong một đơn; đặt có hoặc không cần tài khoản
- Tra cứu và hủy đơn, đánh giá, chat hỗ trợ
- Xác nhận email, quên mật khẩu, hồ sơ cá nhân

**Nhân viên**

- Tra cứu đơn và khách hàng, ghi chú, trả lời chat và yêu cầu hỗ trợ

**Quản trị**

- Đối soát thanh toán, hoàn tiền, hoàn tất đơn, xuất CSV
- Quản lý dịch vụ, tồn chỗ, giá phòng theo đêm, bài viết và FAQ
- Quản lý nhân viên, nhật ký thao tác

| Chi tiết dịch vụ | Trang quản trị |
|---|---|
| ![Trang chi tiết và đặt combo](docs/images/detail.jpg) | ![Trang quản trị](docs/images/admin.jpg) |

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring MVC, Spring Security, Spring Data JPA |
| Database | SQL Server, Flyway; H2 cho demo và kiểm thử |
| Giao diện | Thymeleaf, JavaScript, CSS responsive |
| Kiểm thử | JUnit 5, MockMvc |
| Tích hợp | SMTP, Cloudflare Turnstile, VietQR |

## Kiến trúc

```mermaid
flowchart LR
  Browser[Trình duyệt] --> MVC[MVC Controller]
  Browser --> API[REST API]
  MVC --> Service[Service]
  API --> Service
  Job[Tác vụ hết hạn] --> Service
  Service --> Repo[JPA Repository]
  Repo --> DB[(SQL Server)]
```

Chi tiết: [Kiến trúc và mô hình dữ liệu](docs/ARCHITECTURE.md) · [REST API](docs/API.md)

## Chạy thử

Cần JDK 21, không cần cài SQL Server.

**Windows** (lần đầu sẽ tự tải Maven, chạy kiểm thử và đóng gói):

```powershell
git clone https://github.com/NguyennVietThanh/UEHvivu.git
cd UEHvivu
powershell -ExecutionPolicy Bypass -File .\run-demo.ps1
```

**macOS / Linux** (cần Maven):

```bash
mvn package
java -jar target/uehvivu-1.0.0.jar --spring.profiles.active=demo
```

Mở http://localhost:8080. Tài khoản quản trị của bản demo: `admin@uehvivu.vn` / `DemoAdmin!2026`.

Chạy với SQL Server, sao lưu và khôi phục: xem [hướng dẫn vận hành](docs/OPERATIONS.md).

## Kiểm thử

- **88 kiểm thử tự động** cho nghiệp vụ, API, bảo mật và migration, chạy trên H2.
- **Nhóm kiểm thử riêng trên SQL Server 2022** cho các tình huống đồng thời. Ví dụ: 10 khách cùng tranh 3 chỗ cuối thì đúng 3 đơn thành công; bỏ khóa tồn thì kiểm thử này thất bại.

Kết quả và phạm vi từng lần chạy: [docs/VALIDATION.md](docs/VALIDATION.md)

## Giới hạn hiện tại

- Chưa tích hợp MoMo/VNPay. Thanh toán là mô phỏng, hoặc chuyển khoản qua VietQR do quản trị viên đối soát thủ công.
- Dịch vụ, giá và đối tác trong dữ liệu mẫu là giả định. Ảnh chỉ để minh họa; nguồn và giấy phép ảnh nằm ở trang `/image-credits` của website.

Danh sách đầy đủ: [Trạng thái triển khai](docs/IMPLEMENTATION_STATUS.md)

## Tác giả

**Nguyễn Việt Thành**

- Email: [thanhnguyen.04032004@gmail.com](mailto:thanhnguyen.04032004@gmail.com)
- GitHub: [NguyennVietThanh](https://github.com/NguyennVietThanh)
