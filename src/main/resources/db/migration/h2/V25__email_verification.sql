-- New sign-ups confirm their email by link; accounts that existed before count as confirmed.
ALTER TABLE accounts ADD email_verified BOOLEAN DEFAULT TRUE NOT NULL;
ALTER TABLE accounts ADD verify_token_hash VARCHAR(64);
ALTER TABLE accounts ADD verify_sent_at TIMESTAMP;
CREATE INDEX ix_accounts_verify ON accounts(verify_token_hash);
