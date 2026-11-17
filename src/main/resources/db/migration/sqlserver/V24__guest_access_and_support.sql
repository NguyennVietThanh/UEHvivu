ALTER TABLE bookings ADD guest_access_hash NVARCHAR(100) NULL;
ALTER TABLE support_requests ADD booking_id BIGINT NULL;
CREATE INDEX ix_support_booking ON support_requests(booking_id, id);
GO
