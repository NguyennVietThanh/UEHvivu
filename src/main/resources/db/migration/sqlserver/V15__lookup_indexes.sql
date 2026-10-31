-- Booking detail pages load history and payments by booking; support pages list and rate-limit by account.
CREATE INDEX ix_history_booking ON booking_history(booking_id,id);
CREATE INDEX ix_payments_booking ON payments(booking_id,id);
CREATE INDEX ix_support_account ON support_requests(account_email,created_at);
