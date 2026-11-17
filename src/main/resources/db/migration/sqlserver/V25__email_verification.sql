-- New sign-ups confirm their email by link; accounts that existed before count as confirmed.
ALTER TABLE accounts ADD email_verified BIT NOT NULL CONSTRAINT df_accounts_email_verified DEFAULT 1;
ALTER TABLE accounts ADD verify_token_hash NVARCHAR(64) NULL;
ALTER TABLE accounts ADD verify_sent_at DATETIME2 NULL;
GO
CREATE INDEX ix_accounts_verify ON accounts(verify_token_hash);
GO
