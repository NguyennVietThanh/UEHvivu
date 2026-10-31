CREATE TABLE room_rates (id BIGINT IDENTITY PRIMARY KEY, resource_id BIGINT NOT NULL REFERENCES resources(id), rate_date DATE NOT NULL, price DECIMAL(19,2) NOT NULL CHECK(price>=0), CONSTRAINT uq_room_rate UNIQUE(resource_id,rate_date));
GO
ALTER TABLE booking_items ADD end_date DATE NULL;
GO
UPDATE booking_items SET end_date = DATEADD(DAY, nights, start_date);
GO
ALTER TABLE booking_items ALTER COLUMN end_date DATE NOT NULL;
GO
