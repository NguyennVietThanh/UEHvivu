# Kiểm tra cải tiến giao diện — 30/10/2026

Đã sửa:
- Giá combo trên thẻ ghi riêng phần tour + xe và chú thích chưa gồm phòng.
- Thanh đặt nhanh nhận tổng tiền từ API báo giá, cập nhật theo lựa chọn. Khi tải, lỗi hoặc hết chỗ không giữ giá cũ.
- Hiện tóm tắt số người và phòng; mở sẵn chi tiết báo giá.
- Trên màn hình nhỏ: biểu mẫu đặt trước phần mô tả; tab tìm kiếm dạng 2 x 2; tăng chữ, ô nhập và vùng bấm.
- Tab dịch vụ có aria-pressed; giảm chuyển động theo tùy chọn thiết bị.

Kết quả đã xác minh:
- 28 kiểm thử Java/H2 thành công (27 integration + 1 migration).
- node --check src/main/resources/static/js/app.js: thành công.
- node --test scripts/test-quote-ui.cjs: 3/3 thành công, gồm đồng bộ tổng tiền, phản hồi cũ về trễ, hết chỗ/lỗi.
- Đóng gói JAR thành công bằng tên tạm vì file .jar.original đang bị khóa. Đã sao chép bản đóng gói thành target/uehvivu-1.0.0.jar; hash khớp target/uehvivu-ux.jar.
- Chưa xác minh hình ảnh giao diện mới bằng trình duyệt: localhost:8083 chưa truy cập được từ công cụ. Không coi kiểm thử H2 là kiểm thử SQL Server.

Dùng bản mới với SQL Server: dừng tiến trình ứng dụng cũ bằng Ctrl+C rồi chạy lại:

```cmd
cd /d D:\App\UEHvivu
run-sqlserver.cmd --trust-local-certificate --port 8082
```

Ảnh địa danh, lịch trình thực tế và tìm kiếm theo ngày/số khách chưa bổ sung trong đợt sửa này.
