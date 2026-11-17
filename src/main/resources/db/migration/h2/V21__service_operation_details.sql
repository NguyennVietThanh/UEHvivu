ALTER TABLE offers ADD operator_name VARCHAR(120) DEFAULT '' NOT NULL;
ALTER TABLE offers ADD pickup_point VARCHAR(240) DEFAULT '' NOT NULL;
ALTER TABLE offers ADD dropoff_point VARCHAR(240) DEFAULT '' NOT NULL;
ALTER TABLE offers ADD departure_time VARCHAR(5) DEFAULT '' NOT NULL;
ALTER TABLE offers ADD arrival_time VARCHAR(5) DEFAULT '' NOT NULL;
ALTER TABLE offers ADD baggage_policy VARCHAR(500) DEFAULT '' NOT NULL;

UPDATE offers
SET operator_name='Đối tác vận chuyển UEHvivu',
    pickup_point=departure || ' · Điểm đón xác nhận sau khi đặt',
    dropoff_point='Trung tâm điểm đến · Điểm trả xác nhận trước chuyến đi',
    departure_time='07:00',
    arrival_time='12:00',
    baggage_policy='Mỗi khách 01 kiện hành lý tiêu chuẩn. Hành lý quá khổ cần báo trước cho CSKH.'
WHERE kind='BUS';
