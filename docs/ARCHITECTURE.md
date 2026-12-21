# Kiến trúc UEHvivu

```mermaid
flowchart LR
  Browser[Thymeleaf và JavaScript] --> MVC[MVC Controller]
  Browser --> API[REST API Controller]
  MVC --> Service[CatalogService / BookingService]
  API --> Service
  Service --> Repo[JPA Repository]
  Repo --> DB[(SQL Server)]
  Job[Tác vụ hết hạn] --> Service
```

## Dữ liệu

```mermaid
erDiagram
  accounts ||--o{ bookings : owns
  offers ||--o{ bookings : primary_offer
  bookings ||--o{ booking_items : contains
  offers ||--o{ booking_items : booked
  offers ||--o{ components : contains
  resources ||--o{ components : used_by
  resources ||--o{ stocks : dated
  bookings ||--o{ allocations : holds
  stocks ||--o{ allocations : reserved
  bookings ||--o{ payments : attempts
  bookings ||--o{ booking_history : records
```

Offers là gói bán; resources là tài nguyên hữu hạn. Mỗi component quy định tài nguyên, số ngày lệch từ ngày bắt đầu, thời lượng và đơn vị GUEST/ROOM. Combo chia sẻ tài nguyên với tour, xe, phòng lẻ. Stock duy nhất theo resource_id + service_date, ràng buộc 0 <= reserved <= capacity. Allocation ghi số lượng phân bổ và cờ released để trả tồn đúng một lần.

## Giao dịch và đồng thời

Tạo đơn khóa account để đồng bộ requestKey, sau đó khóa các offer theo ID tăng dần để đồng bộ chỉnh cấu hình, kiểm tra requestKey, tính lại giá, khóa stock theo ID tăng dần và refresh dưới khóa. Chỉ commit khi tất cả thành phần đủ. Hủy/thanh toán/hết hạn khóa booking; giải phóng stock theo cùng thứ tự. Không gọi mạng trong transaction. Tác vụ quét chạy mỗi 30 giây; kiểm tra hết hạn cũng thực hiện khi thanh toán và mở đơn.

reserved bao gồm giữ chỗ và đơn xác nhận. Thanh toán thành công không tăng reserved lần nữa. Khi hoàn tất dịch vụ giữ lại lịch sử tồn của ngày đã qua. Tất cả thời điểm hệ thống lưu UTC, ngày dịch vụ theo Asia/Ho_Chi_Minh.

## Bảo mật

Spring Security session, BCrypt, CSRF. Khách không truy cập đơn của người khác. API quản trị yêu cầu ADMIN; nhân viên (STAFF) chỉ xem đơn, khách hàng và trả lời chat, hỗ trợ. JSON DTO không chứa hash mật khẩu. Cấu hình secret qua biến môi trường. Callback thanh toán ngoài chưa triển khai; endpoint simulated-payments chỉ hoạt động khi bật rõ ràng app.demo-payments.

## Khác biệt với plan dài hạn

Bản đầu gom danh mục vào Offer và tài nguyên vào Resource thay vì mỗi nhóm nhiều bảng riêng; đủ mô hình ngày/tồn và dễ kiểm chứng. Chưa tích hợp nhà cung cấp thật, SMS và voucher. Xem [trạng thái triển khai](IMPLEMENTATION_STATUS.md) để biết phần đã có và chưa có.
