# Trạng thái triển khai

## Có mã nguồn

MVC + REST API; SQL Server config/migration; H2 demo/test riêng; 12 dịch vụ mẫu, 3 điểm đến, lịch 95 ngày; login/register; phân quyền; tính giá; giữ chỗ transaction và khóa tồn; expiry job; đơn của khách; mô phỏng thanh toán/đối soát thủ công; hủy và ghi nhận hoàn tiền; quản trị dịch vụ, thành phần, tồn và đơn; nội dung tĩnh; scripts build/run và tài liệu.

## Chưa kết nối dịch vụ ngoài

Chưa có tài khoản/khóa MoMo hoặc VNPay nên không tuyên bố tích hợp sandbox của các cổng đó. Chưa tích hợp email, Zalo, nhà cung cấp và tồn trực tiếp. Không có thanh toán thật.

## Chưa có trong phiên bản này

thông tin riêng từng hành khách; giá trẻ em; ngày trả phòng tùy ý (hiện theo số đêm gói); CMS bài viết/FAQ; quên mật khẩu và hồ sơ khách; báo cáo tài chính; xuất vé PDF. Các chức năng này cần phát triển thêm nếu yêu cầu nghiệm thu mở rộng.

## Xác minh

Xem VALIDATION.md sau khi chạy build và kiểm tra. Chỉ coi SQL Server đã được xác minh khi test thật với SQL Server thành công; H2 compatibility mode không thay thế được.

## Bổ sung đợt 2

Giỏ tối đa 10 dịch vụ trong một đơn; snapshot từng dòng; cộng dồn tồn chung trước khi giữ chỗ; admin tạo/sửa tài nguyên; mở lịch theo khoảng tối đa 95 ngày, rollback toàn bộ khi có xung đột. Migration V2 giữ lại đơn cũ bằng cách chuyển thành một dòng booking_items.
