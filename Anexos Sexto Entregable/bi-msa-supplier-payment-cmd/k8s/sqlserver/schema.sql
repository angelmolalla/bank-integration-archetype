-- Ejecutar en la base del ambiente con una identidad de despliegue.
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.supplier_payment', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.supplier_payment (
        payment_id CHAR(36) NOT NULL PRIMARY KEY,
        partner_id VARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
        company_id VARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
        creator_id VARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
        approver_id VARCHAR(64) COLLATE Latin1_General_100_BIN2,
        idempotency_key VARCHAR(128) COLLATE Latin1_General_100_BIN2 NOT NULL,
        correlation_id VARCHAR(128) NOT NULL,
        source_account_id VARCHAR(64) COLLATE Latin1_General_100_BIN2 NOT NULL,
        destination_type VARCHAR(16) NOT NULL,
        account_number VARCHAR(34) NOT NULL,
        bank_code NVARCHAR(20) COLLATE Latin1_General_100_BIN2,
        amount_minor BIGINT NOT NULL,
        currency CHAR(3) NOT NULL,
        reference NVARCHAR(64),
        status VARCHAR(32) NOT NULL,
        created_at DATETIMEOFFSET(6) NOT NULL,
        updated_at DATETIMEOFFSET(6) NOT NULL,
        earliest_execution_at DATETIMEOFFSET(6),
        attempt_deadline DATETIMEOFFSET(6),
        core_receipt CHAR(36),
        resolution_evidence VARCHAR(64),
        CONSTRAINT uq_supplier_payment_idempotency UNIQUE (partner_id, company_id, idempotency_key)
    );
END;

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'dbo.supplier_payment') AND name = N'uq_supplier_payment_receipt')
    CREATE UNIQUE INDEX uq_supplier_payment_receipt
        ON dbo.supplier_payment (core_receipt) WHERE core_receipt IS NOT NULL;

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'dbo.supplier_payment') AND name = N'idx_supplier_payment_dispatch')
    CREATE INDEX idx_supplier_payment_dispatch
        ON dbo.supplier_payment (status, earliest_execution_at, created_at);

COMMIT TRANSACTION;
