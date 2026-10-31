-- A customer "deleting" their chat only hides messages up to cleared_through from their own view; staff keep the full history.
CREATE TABLE chat_clears (
 customer_email VARCHAR(254) NOT NULL PRIMARY KEY,
 cleared_through BIGINT NOT NULL,
 cleared_at TIMESTAMP NOT NULL
);
