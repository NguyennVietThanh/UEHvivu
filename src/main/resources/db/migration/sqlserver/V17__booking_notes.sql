-- Staff-only notes on a booking (calls, promises, checks). Never shown on the customer's booking page.
CREATE TABLE booking_notes (
 id BIGINT IDENTITY PRIMARY KEY,
 booking_id BIGINT NOT NULL REFERENCES bookings(id),
 author_email NVARCHAR(160) NOT NULL,
 body NVARCHAR(1000) NOT NULL,
 created_at DATETIME2 NOT NULL
);
CREATE INDEX ix_booking_notes ON booking_notes(booking_id, id);
