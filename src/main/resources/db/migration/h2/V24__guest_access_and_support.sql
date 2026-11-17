ALTER TABLE bookings ADD guest_access_hash VARCHAR(100);
ALTER TABLE support_requests ADD booking_id BIGINT;
CREATE INDEX ix_support_booking ON support_requests(booking_id, id);
