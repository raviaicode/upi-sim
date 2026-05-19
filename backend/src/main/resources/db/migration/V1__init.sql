CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL UNIQUE,
    phone           VARCHAR(20)  NOT NULL UNIQUE,
    password_hash   VARCHAR(200) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE vpa (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES users(id),
    handle          VARCHAR(120) NOT NULL UNIQUE,
    is_primary      BOOLEAN      NOT NULL DEFAULT false,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_vpa_user ON vpa(user_id);

CREATE TABLE wallet (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES users(id),
    balance_minor   BIGINT       NOT NULL DEFAULT 0,
    currency        CHAR(3)      NOT NULL DEFAULT 'INR',
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE(user_id, currency),
    CHECK (balance_minor >= 0)
);

CREATE TABLE txn (
    id              UUID         PRIMARY KEY,
    client_ref      UUID         NOT NULL UNIQUE,
    from_vpa        VARCHAR(120) NOT NULL,
    to_vpa          VARCHAR(120) NOT NULL,
    amount_minor    BIGINT       NOT NULL CHECK (amount_minor > 0),
    currency        CHAR(3)      NOT NULL DEFAULT 'INR',
    status          VARCHAR(20)  NOT NULL,
    note            VARCHAR(200),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at    TIMESTAMPTZ
);
CREATE INDEX idx_txn_from ON txn(from_vpa, created_at DESC);
CREATE INDEX idx_txn_to   ON txn(to_vpa,   created_at DESC);

CREATE TABLE ledger_entry (
    id                   BIGSERIAL PRIMARY KEY,
    txn_id               UUID    NOT NULL REFERENCES txn(id),
    wallet_id            BIGINT  NOT NULL REFERENCES wallet(id),
    direction            VARCHAR(10) NOT NULL CHECK (direction IN ('DEBIT','CREDIT')),
    amount_minor         BIGINT  NOT NULL CHECK (amount_minor > 0),
    balance_after_minor  BIGINT  NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ledger_wallet ON ledger_entry(wallet_id, created_at DESC);
CREATE INDEX idx_ledger_txn    ON ledger_entry(txn_id);
