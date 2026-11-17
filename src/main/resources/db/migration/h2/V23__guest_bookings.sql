ALTER TABLE bookings ALTER COLUMN account_id DROP NOT NULL;
ALTER TABLE bookings ADD contact_email VARCHAR(254) DEFAULT '' NOT NULL;
UPDATE bookings b SET contact_email=(SELECT a.email FROM accounts a WHERE a.id=b.account_id);
CREATE INDEX ix_booking_guest_lookup ON bookings(reference, phone);
