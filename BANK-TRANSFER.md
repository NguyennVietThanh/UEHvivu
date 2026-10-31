# Cấu hình QR ngân hàng

Trong PowerShell, thiết lập trước khi chạy website:

```powershell
$env:APP_BANK_TRANSFER_BANK_ID = 'MA_NGAN_HANG'
$env:APP_BANK_TRANSFER_ACCOUNT_NUMBER = 'SO_TAI_KHOAN'
$env:APP_BANK_TRANSFER_ACCOUNT_NAME = 'TEN_CHU_TAI_KHOAN'
.\run-sqlserver.ps1 -Server THANH -TrustLocalCertificate
```

Thay các giá trị mẫu bằng tài khoản thật. BANK_ID là mã BIN hoặc mã ngân hàng VietQR hỗ trợ. Không bật `-SimulatePayments` khi nhận chuyển khoản thật. Không cấu hình đủ thì QR và thao tác báo chuyển khoản bị vô hiệu hóa.

QR dùng Quick Link https://www.vietqr.io/qr-dong. Trình duyệt gửi ngân hàng, tài khoản, tên người nhận, tổng tiền và mã đơn đến img.vietqr.io để lấy ảnh. Chưa tích hợp webhook hoặc xác thực giao dịch ngân hàng.

Khách báo chuyển khoản => paymentStatus AWAITING_REVIEW; trạng thái đặt chỗ vẫn PENDING_PAYMENT. Admin vào chi tiết đơn, kiểm tra tài khoản ngân hàng thực tế rồi bấm xác nhận đối soát. Lịch sử đơn lưu thông báo. Bấm báo nhiều lần không tạo thêm lịch sử. Thời hạn giữ chỗ không tự gia hạn; đơn hết hạn cần hỗ trợ đối soát/hoàn tiền thủ công, không chuyển lại tiền. Cần bố trí người kiểm tra trong thời gian giữ chỗ trước khi vận hành thật.
