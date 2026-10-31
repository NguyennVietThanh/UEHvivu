-- Reviews come only from customers whose booked service has ended; staff can hide one without deleting it.
CREATE TABLE reviews (
 id BIGINT IDENTITY PRIMARY KEY,
 booking_id BIGINT NOT NULL REFERENCES bookings(id),
 offer_id BIGINT NOT NULL REFERENCES offers(id),
 account_id BIGINT NOT NULL REFERENCES accounts(id),
 author_name NVARCHAR(60) NOT NULL,
 rating INT NOT NULL CHECK (rating BETWEEN 1 AND 5),
 body NVARCHAR(1000) NOT NULL,
 hidden BIT NOT NULL DEFAULT 0,
 created_at DATETIME2 NOT NULL,
 CONSTRAINT uq_review_booking_offer UNIQUE (booking_id, offer_id)
);
CREATE INDEX ix_reviews_offer ON reviews(offer_id, hidden, id);
