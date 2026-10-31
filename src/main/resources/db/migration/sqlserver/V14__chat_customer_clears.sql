-- A customer "deleting" their chat only hides messages up to cleared_through from their own view; staff keep the full history.
CREATE TABLE chat_clears (
 customer_email NVARCHAR(254) NOT NULL PRIMARY KEY,
 cleared_through BIGINT NOT NULL,
 cleared_at DATETIME2 NOT NULL
);
