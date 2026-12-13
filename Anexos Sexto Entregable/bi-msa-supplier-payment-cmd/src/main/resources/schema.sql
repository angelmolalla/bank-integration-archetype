CREATE TABLE IF NOT EXISTS supplier_payment (
    payment_id UUID PRIMARY KEY,
    partner_id VARCHAR(64) NOT NULL,
    company_id VARCHAR(64) NOT NULL,
    creator_id VARCHAR(64) NOT NULL,
    approver_id VARCHAR(64),
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128) NOT NULL,
    source_account_id VARCHAR(64) NOT NULL,
    destination_type VARCHAR(16) NOT NULL,
    account_number VARCHAR(34) NOT NULL,
    bank_code VARCHAR(20),
    amount_minor BIGINT NOT NULL,
    currency CHAR(3) NOT NULL,
    reference VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    earliest_execution_at TIMESTAMP WITH TIME ZONE,
    attempt_deadline TIMESTAMP WITH TIME ZONE,
    core_receipt UUID UNIQUE,
    resolution_evidence VARCHAR(64),
    CONSTRAINT uq_supplier_payment_idempotency UNIQUE (partner_id, company_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_supplier_payment_dispatch ON supplier_payment (status, earliest_execution_at, created_at);

CREATE TABLE IF NOT EXISTS demo_core_debit (
    receipt UUID PRIMARY KEY,
    source_account_id VARCHAR(64) NOT NULL,
    destination_type VARCHAR(16) NOT NULL,
    account_number VARCHAR(34) NOT NULL,
    bank_code VARCHAR(20),
    amount_minor BIGINT NOT NULL,
    currency CHAR(3) NOT NULL,
    booked_at TIMESTAMP WITH TIME ZONE NOT NULL
);
