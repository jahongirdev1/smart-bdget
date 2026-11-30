CREATE TABLE IF NOT EXISTS accounts (
    id          BIGSERIAL PRIMARY KEY,
    iban        VARCHAR(34) NOT NULL UNIQUE,
    owner_label VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS import_batches (
    id             BIGSERIAL PRIMARY KEY,
    file_name      VARCHAR(255) NOT NULL,
    imported_at    TIMESTAMP NOT NULL,
    rows_total     INT NOT NULL,
    rows_accepted  INT NOT NULL,
    rows_rejected  INT NOT NULL
);

CREATE TABLE IF NOT EXISTS transactions (
    id           BIGSERIAL PRIMARY KEY,
    batch_id     BIGINT NOT NULL REFERENCES import_batches (id) ON DELETE CASCADE,
    reference    VARCHAR(40) NOT NULL,
    account_id   BIGINT NOT NULL REFERENCES accounts (id),
    booked_on    DATE NOT NULL,
    amount       NUMERIC(18, 2) NOT NULL,
    currency     CHAR(3) NOT NULL,
    amount_kzt   NUMERIC(18, 2) NOT NULL,
    merchant     VARCHAR(200) NOT NULL,
    category     VARCHAR(40) NOT NULL
);

ALTER TABLE transactions ADD COLUMN IF NOT EXISTS flow VARCHAR(10) NOT NULL DEFAULT 'EXPENSE';

CREATE INDEX IF NOT EXISTS idx_transactions_booked_on ON transactions (booked_on);
CREATE INDEX IF NOT EXISTS idx_transactions_category ON transactions (category);

CREATE TABLE IF NOT EXISTS app_pin (
    id              SMALLINT PRIMARY KEY CHECK (id = 1),
    pin_hash        VARCHAR(64) NOT NULL,
    salt            VARCHAR(32) NOT NULL,
    failed_attempts INT NOT NULL,
    locked_until    TIMESTAMP
);

CREATE TABLE IF NOT EXISTS clients (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    phone      VARCHAR(20),
    iin_bin    CHAR(12),
    note       VARCHAR(500),
    created_on DATE NOT NULL
);

CREATE TABLE IF NOT EXISTS receivables (
    id           BIGSERIAL PRIMARY KEY,
    client_id    BIGINT NOT NULL REFERENCES clients (id),
    total_kzt    NUMERIC(18, 2) NOT NULL CHECK (total_kzt > 0),
    issued_on    DATE NOT NULL,
    first_due_on DATE NOT NULL,
    installments INT NOT NULL CHECK (installments BETWEEN 1 AND 120),
    note         VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS loans (
    id                  BIGSERIAL PRIMARY KEY,
    lender              VARCHAR(100) NOT NULL,
    principal_kzt       NUMERIC(18, 2) NOT NULL CHECK (principal_kzt > 0),
    annual_rate_percent NUMERIC(4, 2) NOT NULL CHECK (annual_rate_percent >= 0),
    term_months         INT NOT NULL CHECK (term_months BETWEEN 1 AND 360),
    issued_on           DATE NOT NULL,
    statement_keyword   VARCHAR(100) NOT NULL,
    note                VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS receivable_payments (
    id            BIGSERIAL PRIMARY KEY,
    receivable_id BIGINT NOT NULL REFERENCES receivables (id) ON DELETE CASCADE,
    paid_on       DATE NOT NULL,
    amount_kzt    NUMERIC(18, 2) NOT NULL CHECK (amount_kzt > 0)
);

CREATE TABLE IF NOT EXISTS rejected_rows (
    id          BIGSERIAL PRIMARY KEY,
    batch_id    BIGINT NOT NULL REFERENCES import_batches (id) ON DELETE CASCADE,
    line_number INT NOT NULL,
    raw_line    TEXT NOT NULL,
    reason      VARCHAR(60) NOT NULL
);
