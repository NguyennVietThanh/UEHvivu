CREATE TABLE chat_messages (
 id BIGINT IDENTITY PRIMARY KEY,
 customer_email NVARCHAR(254) NOT NULL,
 sender_email NVARCHAR(254) NOT NULL,
 from_admin BIT NOT NULL,
 body NVARCHAR(2000) NOT NULL,
 request_key VARCHAR(36) NOT NULL UNIQUE,
 created_at DATETIME2 NOT NULL
);
CREATE INDEX ix_chat_customer ON chat_messages(customer_email,id);
CREATE INDEX ix_chat_rate ON chat_messages(sender_email,created_at);
