-- Complemento de schema.sql para dev y test con PAYMENTS_DEMO_ENABLED=true.
IF OBJECT_ID(N'dbo.demo_core_debit', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.demo_core_debit (
        receipt CHAR(36) NOT NULL PRIMARY KEY,
        source_account_id VARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
        destination_type VARCHAR(16) NOT NULL,
        account_number VARCHAR(34) NOT NULL,
        bank_code NVARCHAR(20) COLLATE Latin1_General_100_BIN2,
        amount_minor BIGINT NOT NULL,
        currency CHAR(3) NOT NULL,
        booked_at DATETIMEOFFSET(6) NOT NULL
    );
END;
