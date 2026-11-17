-- "Quên mật khẩu": SHA-256 of the emailed reset token and when it was sent (valid one hour, used once).
ALTER TABLE accounts ADD reset_token_hash NVARCHAR(64) NULL;
ALTER TABLE accounts ADD reset_sent_at DATETIME2 NULL;
GO
CREATE INDEX ix_accounts_reset ON accounts(reset_token_hash);
GO
