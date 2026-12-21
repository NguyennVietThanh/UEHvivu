# REST API v1

Base `/api/v1`. JSON; session cookie và CSRF cho các thao tác ghi. Lấy token và tên header từ meta `_csrf` / `_csrf_header` trong trang HTML. Login là form POST `/login` với username, password, _csrf. API không sử dụng JWT.

| Method | Path | Quyền / tác dụng |
|---|---|---|
| GET | /offers?kind=COMBO&destination=dalat&page=0&size=12 | Công khai; size tối đa 50 |
| GET | /offers/{id} | Công khai |
| POST | /quotes | Công khai + CSRF; báo giá |
| POST | /bookings | Công khai + CSRF; tạo/giữ chỗ, trả 201 và Location. Khách vãng lai bị giới hạn số lần (429) và cần Turnstile khi được cấu hình |
| GET | /bookings | Đơn của khách |
| GET | /bookings/{id} | Chủ đơn hoặc admin |
| POST | /bookings/{id}/cancellations | Hủy toàn đơn |
| POST | /bookings/{id}/simulated-payments | Mô phỏng có cờ bật riêng |
| GET, POST | /admin/offers | Admin danh sách/thêm |
| PUT | /admin/offers/{id} | Admin sửa |
| GET, PUT | /admin/offers/{id}/components | Admin cấu hình thành phần |
| GET | /admin/resources | Admin danh sách tài nguyên |
| GET | /admin/stocks?from=YYYY-MM-DD&to=YYYY-MM-DD | Admin, tối đa 31 ngày |
| PUT | /admin/stocks | Admin công suất |
| GET | /admin/bookings | Admin tìm, lọc, phân trang đơn (xem bên dưới) |
| POST | /admin/bookings/{id}/manual-payments | Admin đối soát |
| POST | /admin/bookings/{id}/refund-confirmations | Admin ghi nhận hoàn tiền |
| POST | /admin/bookings/{id}/completions | Admin hoàn tất sau ngày kết thúc |

Báo giá: `{"offerId":1,"date":"YYYY-MM-DD","guests":2,"rooms":1}`. Dịch vụ phòng thêm `endDate` (ngày trả phòng, 1–14 đêm; bỏ trống = số đêm mặc định của dịch vụ); dịch vụ khác gửi `endDate` trả 400. Kết quả có `nights` và `details` gồm giá từng đêm. Thiếu lịch cho bất kỳ đêm nào trả 409; một đêm hết chỗ thì `available=false` và không tạo được đơn.

Tạo đơn: thêm `contactName`, `phone`, `requestKey` (UUID từ frontend). Giữ nguyên key khi retry cùng yêu cầu để tránh trùng.

Mô phỏng/đối soát: `{"outcome":"SUCCESS","eventKey":"UUID"}` hoặc FAILURE. Mỗi attempt có key riêng; gửi lại cùng event không xử lý lần nữa. Chỉ admin được gọi manual-payments.

Mã lỗi: 400 đầu vào, 401 chưa đăng nhập, 403 quyền/CSRF, 404 không có hoặc không thuộc quyền, 409 xung đột tồn/trạng thái. Nội dung lỗi API `{ "message": "..." }`; lỗi Spring Security có thể dùng định dạng mặc định.

## API bổ sung giỏ và tài nguyên

- POST `/cart-quotes`: `{items:[{offerId,date,guests,rooms},...]}` kiểm tra tổng tồn và giá.
- POST `/bookings/cart`: thêm contactName, phone, requestKey; tạo một đơn và giữ toàn bộ giỏ nguyên tử.
- GET `/bookings/{id}/items`: các dòng giá và lịch snapshot, chỉ chủ đơn/admin.
- POST `/admin/resources`, PUT `/admin/resources/{id}`: name, kind, destination, capacityPerUnit, nightlyPrice. Loại và điểm đến không đổi sau tạo.
- PUT `/admin/stock-ranges`: resourceId, from, to, capacity. Tối đa 95 ngày; lỗi một ngày rollback toàn khoảng.

## Phân trang

Các danh sách lấy theo trang ngay trong database (`OFFSET/FETCH`), không tải hết rồi cắt.

- API admin trả `{items, page, size, totalItems, totalPages}`; `page` bắt đầu từ 0, `size` 1–50 (mặc định 15); `page` vượt quá trang cuối thì trả trang cuối: `GET /admin/offers`, `/admin/resources`, `/admin/posts`, `/admin/faqs`, `/admin/room-rates?resourceId=&from=&to=`, `/admin/bookings`.
- `GET /admin/resources/all`: toàn bộ tài nguyên (danh sách ngắn) cho ô chọn trong form lịch và thành phần dịch vụ.
- `GET /offers` (công khai) vẫn trả `{items, total, page}`, giờ lọc và chia trang trong database.
- Trang web: `/explore` (12 mỗi trang), `/blog` (9), `/bookings` (10) nhận `?page=` bắt đầu từ 1; giá trị sai hiểu là trang 1, vượt quá hiểu là trang cuối; liên kết chuyển trang giữ bộ lọc.

## Tìm đơn trong admin

GET `/admin/bookings?q=&status=&payment=&from=&to=&samples=false&sort=created&page=0&size=20`. Lọc và phân trang trong database.

- `q`: tìm trong mã đơn, tên liên hệ, số điện thoại, email tài khoản; không phân biệt hoa thường; `%`, `_`, `[` là ký tự thường. Tối đa 100 ký tự.
- `status`: PENDING_PAYMENT, CONFIRMED, CANCELLED, EXPIRED, COMPLETED. `payment`: PENDING, SUCCEEDED, FAILED, REFUND_REQUESTED, REFUNDED.
- `from`, `to`: khoảng ngày đi (YYYY-MM-DD); `to` trước `from` trả 400.
- `samples=true`: gồm cả đơn mẫu do `database/seed-10-per-table.sql` nạp (mặc định ẩn).
- `sort`: `created` (mới tạo trước) hoặc `start` (ngày đi gần nhất). `size` 1–50.

Kết quả: `{items:[{id,reference,title,date,total,status,paymentStatus,contactName,phone,email,sample,createdAt}], page, size, totalItems, totalPages}`.

## Trẻ em, em bé và hành khách

- Mỗi lựa chọn dịch vụ (`/quotes`, `/cart-quotes`, `/bookings`, `/bookings/cart`) có `guests` = người lớn + trẻ em (người chiếm ghế/giường), `children` = số trẻ 2–11 tuổi trong đó, `infants` = em bé dưới 2 tuổi (thêm ngoài `guests`, không chiếm ghế, không tính sức chứa phòng). Cần ít nhất 1 người lớn; em bé không vượt số người lớn. Bỏ trống `children`, `infants` = 0.
- Giá mỗi khách (tour, xe, phần tour + xe của combo): người lớn 100%, trẻ em `childPercent`%, em bé `infantPercent`% của dịch vụ (mặc định 75% và 0%, admin sửa trong danh mục; `OfferInput` bắt buộc gửi hai trường này). Giá phòng tính theo phòng.
- `/bookings` và `/bookings/cart` bắt buộc `travelers: [{fullName, ageGroup: ADULT|CHILD|INFANT}]` cho cả đoàn: đúng số người lớn, trẻ em, em bé của dòng lớn nhất trong đơn; sai trả 400 trước khi giữ chỗ. Chỉ chủ đơn và admin xem danh sách trên trang đơn.

## Giá phòng theo đêm

- GET `/admin/room-rates?resourceId=&from=&to=`: giá riêng trong khoảng (tối đa 95 ngày), `[{date, price}]`.
- PUT `/admin/room-rates`: `{resourceId, from, to, price, weekdays:[1..7]}` (1 = thứ Hai … 7 = Chủ nhật). Đặt `price` cho các đêm thuộc thứ đã chọn; `price: null` xóa giá riêng. Chỉ tài nguyên phòng. Trả `{updated: số đêm}`.

Giá một đêm = giá riêng của ngày đó nếu có, ngược lại giá mặc định (giá dịch vụ với phòng lẻ, giá phòng của tài nguyên với combo). Đêm thứ Sáu = nhận phòng thứ Sáu. Đơn đã đặt giữ nguyên giá đã chốt.

## Bài viết cẩm nang và FAQ (admin)

- GET, POST `/admin/posts`; PUT, DELETE `/admin/posts/{id}`: `{title, slug, summary, body, imageKey, published}`. `slug` để trống thì tự tạo từ tiêu đề (bỏ dấu); trùng trả 409, sai định dạng trả 400. `body` là chữ thuần: dòng `## ` là tiêu đề mục, `- ` là gạch đầu dòng; HTML hiển thị như chữ. `publishedAt` đặt ở lần xuất bản đầu.
- GET, POST `/admin/faqs`; PUT, DELETE `/admin/faqs/{id}`: `{question, answer, sortOrder, published}`; trang FAQ xếp theo `sortOrder` tăng dần.
- Trang công khai: `/blog`, `/blog/{slug}` (chỉ bài đã xuất bản), `/faq`.

## Tài khoản

Trang `/account` (đã đăng nhập): sửa họ tên và số điện thoại (điền sẵn khi đặt chuyến); đổi mật khẩu cần mật khẩu hiện tại, mật khẩu mới 10 ký tự–72 byte, khác mật khẩu cũ; đổi xong cấp session id mới. Email là tên đăng nhập nên chưa đổi tại đây.

Đăng nhập sai 5 lần cho một email từ một địa chỉ IP, hoặc 20 lần từ một IP, trong 15 phút: các lần đăng nhập tiếp theo từ IP đó bị chặn (`/login?locked`) cho tới khi hết 15 phút. Bộ đếm nằm trong bộ nhớ (mất khi khởi động lại, chỉ cho một instance).

## Đăng nhập quay lại trang trước

`/login?next=/offers/1` và `/register?next=...`: sau khi đăng nhập chuyển về `next`. Chỉ nhận đường dẫn nội bộ bắt đầu bằng `/` (từ chối `//host`, `/\host`, URL tuyệt đối) để chống open redirect.

Giỏ lưu lựa chọn trong localStorage, không lưu contact/giá/secret. Mọi giá và quyền kiểm tra tại server. Hủy toàn đơn trước ngày bắt đầu sớm nhất. Hoàn tất sau ngày kết thúc muộn nhất.
