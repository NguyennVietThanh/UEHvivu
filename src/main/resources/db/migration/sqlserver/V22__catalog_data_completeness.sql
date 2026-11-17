UPDATE offers SET highlights=CASE kind
  WHEN N'BUS' THEN N'Ghế ngồi theo lịch đã chọn' + CHAR(10) + N'Điều hòa và khoang hành lý' + CHAR(10) + N'Hỗ trợ xác nhận điểm đón'
  WHEN N'ROOM' THEN N'Phòng riêng cho 2 khách' + CHAR(10) + N'Điều hòa, Wi-Fi và phòng tắm riêng' + CHAR(10) + N'Dọn phòng hằng ngày'
  ELSE N'Hành trình được UEHvivu chọn lọc' + CHAR(10) + N'Hỗ trợ trước và trong chuyến đi'
END WHERE LTRIM(RTRIM(highlights))=N'';
GO
UPDATE offers SET includes=CASE kind
  WHEN N'BUS' THEN N'Một lượt xe theo hành trình' + CHAR(10) + N'Hành lý tiêu chuẩn' + CHAR(10) + N'Bảo hiểm hành khách'
  WHEN N'ROOM' THEN N'Một đêm phòng tiêu chuẩn' + CHAR(10) + N'Thuế và phí dịch vụ' + CHAR(10) + N'Tiện nghi theo mô tả'
  ELSE N'Dịch vụ theo chương trình' + CHAR(10) + N'Hỗ trợ đặt chỗ'
END WHERE LTRIM(RTRIM(includes))=N'';
GO
UPDATE offers SET excludes=CASE kind
  WHEN N'BUS' THEN N'Lượt về nếu không ghi rõ' + CHAR(10) + N'Đón ngoài điểm hẹn' + CHAR(10) + N'Chi phí cá nhân'
  WHEN N'ROOM' THEN N'Ăn uống và minibar' + CHAR(10) + N'Nhận phòng sớm hoặc trả phòng muộn'
  ELSE N'Chi phí cá nhân' + CHAR(10) + N'Dịch vụ không nêu trong phần bao gồm'
END WHERE LTRIM(RTRIM(excludes))=N'';
GO
UPDATE offers SET
  operator_name=N'UEHvivu và đối tác vận chuyển địa phương',
  pickup_point=CASE destination
    WHEN N'dalat' THEN N'Bến xe Miền Đông mới · TP. Hồ Chí Minh'
    WHEN N'phuquoc' THEN N'Sân bay hoặc bến tàu Phú Quốc · Xác nhận theo lịch đến'
    WHEN N'vungtau' THEN N'Nhà Văn hóa Thanh Niên · TP. Hồ Chí Minh'
    WHEN N'nhatrang' THEN N'Bến xe Miền Đông mới · TP. Hồ Chí Minh'
    WHEN N'cantho' THEN N'Nhà Văn hóa Thanh Niên · TP. Hồ Chí Minh'
    ELSE departure + N' · Điểm hẹn xác nhận trước chuyến đi' END,
  dropoff_point=CASE destination
    WHEN N'dalat' THEN N'Khách sạn trong gói · Trung tâm Đà Lạt'
    WHEN N'phuquoc' THEN N'Khách sạn trong gói · Phú Quốc'
    WHEN N'vungtau' THEN N'Khách sạn trong gói · Trung tâm Vũng Tàu'
    WHEN N'nhatrang' THEN N'Khách sạn trong gói · Trung tâm Nha Trang'
    WHEN N'cantho' THEN N'Khách sạn trong gói · Bến Ninh Kiều'
    ELSE N'Khách sạn trong gói · Xác nhận trước chuyến đi' END,
  departure_time=CASE destination
    WHEN N'dalat' THEN N'22:00' WHEN N'phuquoc' THEN N'08:00' WHEN N'vungtau' THEN N'06:00'
    WHEN N'nhatrang' THEN N'20:30' WHEN N'cantho' THEN N'06:00' ELSE N'07:00' END,
  arrival_time=CASE destination
    WHEN N'dalat' THEN N'05:30' WHEN N'phuquoc' THEN N'09:00' WHEN N'vungtau' THEN N'08:30'
    WHEN N'nhatrang' THEN N'06:30' WHEN N'cantho' THEN N'09:30' ELSE N'12:00' END,
  baggage_policy=N'Mỗi khách 01 kiện hành lý tối đa 20 kg và 01 hành lý xách tay. Hành lý quá khổ cần báo trước cho CSKH.'
WHERE kind=N'COMBO' AND LOWER(transport) LIKE N'%xe%' AND LTRIM(RTRIM(departure_time))=N'';
GO
