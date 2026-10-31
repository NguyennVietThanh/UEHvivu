ALTER TABLE offers ADD child_percent INT NOT NULL CONSTRAINT df_offers_child_percent DEFAULT 75, infant_percent INT NOT NULL CONSTRAINT df_offers_infant_percent DEFAULT 0;
GO
ALTER TABLE offers ADD CONSTRAINT ck_offers_age_percent CHECK (child_percent BETWEEN 0 AND 100 AND infant_percent BETWEEN 0 AND 100);
GO
ALTER TABLE booking_items ADD children INT NOT NULL CONSTRAINT df_items_children DEFAULT 0, infants INT NOT NULL CONSTRAINT df_items_infants DEFAULT 0;
GO
CREATE TABLE booking_travelers (id BIGINT IDENTITY PRIMARY KEY, booking_id BIGINT NOT NULL REFERENCES bookings(id), full_name NVARCHAR(100) NOT NULL, age_group NVARCHAR(10) NOT NULL CHECK(age_group IN ('ADULT','CHILD','INFANT')));
CREATE INDEX ix_travelers_booking ON booking_travelers(booking_id);
GO
