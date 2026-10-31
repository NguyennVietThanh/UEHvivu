CREATE TABLE posts (id BIGINT IDENTITY PRIMARY KEY, slug NVARCHAR(80) NOT NULL UNIQUE, title NVARCHAR(160) NOT NULL, summary NVARCHAR(300) NOT NULL, body NVARCHAR(4000) NOT NULL, image_key NVARCHAR(20) NOT NULL, published BIT NOT NULL, published_at DATETIME2 NULL, updated_at DATETIME2 NOT NULL);
CREATE TABLE faqs (id BIGINT IDENTITY PRIMARY KEY, question NVARCHAR(300) NOT NULL, answer NVARCHAR(2000) NOT NULL, sort_order INT NOT NULL, published BIT NOT NULL);
CREATE INDEX ix_posts_published ON posts(published, published_at);
CREATE INDEX ix_faqs_order ON faqs(published, sort_order);
GO
-- Content that used to be hard-coded in templates/content.html.
INSERT INTO posts(slug,title,summary,body,image_key,published,published_at,updated_at) VALUES
(N'hanh-ly-nhe-trai-nghiem-day', N'Hành lý nhẹ. Trải nghiệm đầy.',
 N'Mẹo chọn lịch, chuẩn bị hành lý và đặt combo cho chuyến đi đầu tiên cùng hội bạn.',
 N'## Trước một chuyến đi cùng hội bạn
Thống nhất ngày khởi hành, số người và ngân sách trước khi chọn gói. Kiểm tra điểm đón, giờ nhận phòng và những dịch vụ đã bao gồm để không đặt trùng.

- Giấy tờ cá nhân và thông tin liên hệ của nhóm.
- Quần áo phù hợp, giày dễ đi, áo khoác hoặc đồ đi biển.
- Sạc, pin dự phòng và vật dụng cá nhân cần thiết.
- Lưu mã booking và xem lại chính sách hủy.

## Chọn phòng đúng cho cả nhóm
Phòng mẫu trong UEHvivu có sức chứa 2 khách. Nhóm 3–4 người cần ít nhất 2 phòng. Hãy nhìn tổng giá sau khi chọn số phòng, thay vì chỉ nhìn giá cơ sở trên thẻ combo.

## Ba điểm đến, ba nhịp đi
Đà Lạt dành cho những ngày muốn chậm lại. Vũng Tàu phù hợp một chuyến nghỉ ngắn. Với Phú Quốc, hãy sắp xếp chặng đến đảo riêng vì combo demo chỉ gồm xe tại đảo.',
 N'vungtau', 1, SYSUTCDATETIME(), SYSUTCDATETIME());
INSERT INTO faqs(question,answer,sort_order,published) VALUES
(N'Combo gồm những dịch vụ gì?', N'Gồm trải nghiệm tour, xe và phòng theo cấu hình từng gói. Trang chi tiết và báo giá hiển thị các thành phần, ngày sử dụng và số lượng.', 10, 1),
(N'Giá hiển thị trên thẻ combo đã gồm phòng chưa?', N'Chưa. Giá cơ sở trên thẻ combo là phần tour + xe mỗi khách. Báo giá tại trang chi tiết cộng số phòng × giá phòng từng đêm và trừ ưu đãi.', 20, 1),
(N'Giá phòng có khác nhau theo ngày không?', N'Có thể. Giá phòng tính theo từng đêm; cuối tuần hoặc dịp đặc biệt có thể khác ngày thường. Xem giá từng đêm trong phần chi tiết của báo giá trước khi đặt.', 30, 1),
(N'Đặt Phú Quốc có bao gồm vé máy bay không?', N'Không. Xe trong gói Phú Quốc là xe đưa đón tại đảo. Bạn cần tự sắp xếp phương tiện ra đảo.', 40, 1),
(N'Vì sao không thể chọn một ngày?', N'Lịch có thể chưa mở bán hoặc một thành phần đã hết chỗ. Bản demo nạp lịch trong khoảng 95 ngày từ lần khởi tạo; admin có thể bổ sung.', 50, 1),
(N'Thanh toán mô phỏng có trừ tiền không?', N'Không. Các nút mô phỏng chỉ tạo giao dịch kiểm thử trong hệ thống.', 60, 1),
(N'Có thể hủy đơn không?', N'Bạn có thể hủy trước ngày khởi hành theo chính sách lưu trong đơn. Đơn đã thanh toán cần đối soát hoàn tiền thủ công.', 70, 1);
GO
