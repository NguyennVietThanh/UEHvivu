ALTER TABLE bookings ALTER COLUMN account_id BIGINT NULL;
ALTER TABLE bookings ADD contact_email NVARCHAR(254) NOT NULL CONSTRAINT df_bookings_contact_email DEFAULT N'';
GO
UPDATE b SET contact_email=a.email FROM bookings b JOIN accounts a ON a.id=b.account_id;
CREATE INDEX ix_booking_guest_lookup ON bookings(reference, phone);
GO
