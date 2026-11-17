ALTER TABLE offers ADD
  operator_name NVARCHAR(120) NOT NULL CONSTRAINT df_offers_operator_name DEFAULT N'',
  pickup_point NVARCHAR(240) NOT NULL CONSTRAINT df_offers_pickup_point DEFAULT N'',
  dropoff_point NVARCHAR(240) NOT NULL CONSTRAINT df_offers_dropoff_point DEFAULT N'',
  departure_time NVARCHAR(5) NOT NULL CONSTRAINT df_offers_departure_time DEFAULT N'',
  arrival_time NVARCHAR(5) NOT NULL CONSTRAINT df_offers_arrival_time DEFAULT N'',
  baggage_policy NVARCHAR(500) NOT NULL CONSTRAINT df_offers_baggage_policy DEFAULT N'';
GO
UPDATE offers
SET operator_name=N'Đối tác vận chuyển UEHvivu',
    pickup_point=departure + N' · Điểm đón xác nhận sau khi đặt',
    dropoff_point=N'Trung tâm điểm đến · Điểm trả xác nhận trước chuyến đi',
    departure_time=N'07:00',
    arrival_time=N'12:00',
    baggage_policy=N'Mỗi khách 01 kiện hành lý tiêu chuẩn. Hành lý quá khổ cần báo trước cho CSKH.'
WHERE kind=N'BUS';
GO
