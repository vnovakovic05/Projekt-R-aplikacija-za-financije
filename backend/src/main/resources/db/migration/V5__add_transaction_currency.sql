ALTER TABLE transactions
    ADD COLUMN currency varchar(3) NOT NULL DEFAULT 'EUR',
    ADD CONSTRAINT ck_transactions_currency_format CHECK (currency ~ '^[A-Z]{3}$');
