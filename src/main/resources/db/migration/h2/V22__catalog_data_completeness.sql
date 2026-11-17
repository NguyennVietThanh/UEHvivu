UPDATE offers SET highlights=CASE kind
  WHEN 'BUS' THEN 'Ghế ngồi theo lịch đã chọn' || CHAR(10) || 'Điều hòa và khoang hành lý' || CHAR(10) || 'Hỗ trợ xác nhận điểm đón'
  WHEN 'ROOM' THEN 'Phòng riêng cho 2 khách' || CHAR(10) || 'Điều hòa, Wi-Fi và phòng tắm riêng' || CHAR(10) || 'Dọn phòng hằng ngày'
  ELSE 'Hành trình được UEHvivu chọn lọc' || CHAR(10) || 'Hỗ trợ trước và trong chuyến đi'
END WHERE TRIM(highlights)='';

UPDATE offers SET includes=CASE kind
  WHEN 'BUS' THEN 'Một lượt xe theo hành trình' || CHAR(10) || 'Hành lý tiêu chuẩn' || CHAR(10) || 'Bảo hiểm hành khách'
  WHEN 'ROOM' THEN 'Một đêm phòng tiêu chuẩn' || CHAR(10) || 'Thuế và phí dịch vụ' || CHAR(10) || 'Tiện nghi theo mô tả'
  ELSE 'Dịch vụ theo chương trình' || CHAR(10) || 'Hỗ trợ đặt chỗ'
END WHERE TRIM(includes)='';

UPDATE offers SET excludes=CASE kind
  WHEN 'BUS' THEN 'Lượt về nếu không ghi rõ' || CHAR(10) || 'Đón ngoài điểm hẹn' || CHAR(10) || 'Chi phí cá nhân'
  WHEN 'ROOM' THEN 'Ăn uống và minibar' || CHAR(10) || 'Nhận phòng sớm hoặc trả phòng muộn'
  ELSE 'Chi phí cá nhân' || CHAR(10) || 'Dịch vụ không nêu trong phần bao gồm'
END WHERE TRIM(excludes)='';

UPDATE offers SET
  operator_name='UEHvivu và đối tác vận chuyển địa phương',
  pickup_point=CASE destination
    WHEN 'dalat' THEN 'Bến xe Miền Đông mới · TP. Hồ Chí Minh'
    WHEN 'phuquoc' THEN 'Sân bay hoặc bến tàu Phú Quốc · Xác nhận theo lịch đến'
    WHEN 'vungtau' THEN 'Nhà Văn hóa Thanh Niên · TP. Hồ Chí Minh'
    WHEN 'nhatrang' THEN 'Bến xe Miền Đông mới · TP. Hồ Chí Minh'
    WHEN 'cantho' THEN 'Nhà Văn hóa Thanh Niên · TP. Hồ Chí Minh'
    ELSE departure || ' · Điểm hẹn xác nhận trước chuyến đi' END,
  dropoff_point=CASE destination
    WHEN 'dalat' THEN 'Khách sạn trong gói · Trung tâm Đà Lạt'
    WHEN 'phuquoc' THEN 'Khách sạn trong gói · Phú Quốc'
    WHEN 'vungtau' THEN 'Khách sạn trong gói · Trung tâm Vũng Tàu'
    WHEN 'nhatrang' THEN 'Khách sạn trong gói · Trung tâm Nha Trang'
    WHEN 'cantho' THEN 'Khách sạn trong gói · Bến Ninh Kiều'
    ELSE 'Khách sạn trong gói · Xác nhận trước chuyến đi' END,
  departure_time=CASE destination
    WHEN 'dalat' THEN '22:00' WHEN 'phuquoc' THEN '08:00' WHEN 'vungtau' THEN '06:00'
    WHEN 'nhatrang' THEN '20:30' WHEN 'cantho' THEN '06:00' ELSE '07:00' END,
  arrival_time=CASE destination
    WHEN 'dalat' THEN '05:30' WHEN 'phuquoc' THEN '09:00' WHEN 'vungtau' THEN '08:30'
    WHEN 'nhatrang' THEN '06:30' WHEN 'cantho' THEN '09:30' ELSE '12:00' END,
  baggage_policy='Mỗi khách 01 kiện hành lý tối đa 20 kg và 01 hành lý xách tay. Hành lý quá khổ cần báo trước cho CSKH.'
WHERE kind='COMBO' AND LOWER(transport) LIKE '%xe%' AND TRIM(departure_time)='';
