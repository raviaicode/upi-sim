# UPI-Style P2P Payment Simulator

A small but production-shaped peer-to-peer payment system inspired by UPI. The goal of this
project is to demonstrate the engineering primitives that real fintech systems rely on:

- **Double-entry bookkeeping** — every transfer produces exactly one debit row and one
  credit row in the `ledger_entry` table. The sum of debits always equals the sum of credits.
  Balances on `wallet` are a cached projection of the ledger; the ledger is the source of truth.
- **Idempotent transfers** — every transfer request carries a `clientRef` (UUID). Sending the
  same `clientRef` twice (network retry, double-tap on a button) never produces a second debit;
  the original transaction is returned instead.
- **Pessimistic locking with deterministic order** — concurrent transfers `SELECT ... FOR UPDATE`
  the involved wallets in `min(userId), max(userId)` order. This eliminates the classic A→B / B→A
  deadlock and guarantees no overdraw under contention.
- **Money as integer minor units** — balances and amounts are `BIGINT` in paise. No floats anywhere
  in the money path.

## Stack

- Java 21, Spring Boot 3.3, Spring Data JPA, Spring Security (JWT)
- PostgreSQL 16, Flyway migrations
- JUnit 5 + Testcontainers (real Postgres in CI)
- React + Vite + TypeScript (frontend, separate folder)

## Quick start

```bash
# 1. Start Postgres
docker compose up -d postgres

# 2. Run the backend
cd backend
./mvnw spring-boot:run    # or: mvn spring-boot:run

# 3. Hit the API
curl -X POST localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Alice","email":"alice@example.com","phone":"9000000001","password":"password123"}'
```

## API

| Method | Path                       | Auth | Purpose                                      |
|--------|----------------------------|------|----------------------------------------------|
| POST   | `/api/auth/register`       | no   | Create user + wallet + primary VPA           |
| POST   | `/api/auth/login`          | no   | Returns JWT                                  |
| GET    | `/api/wallet`              | yes  | Current balance                              |
| POST   | `/api/wallet/topup`        | yes  | Mock load money (demo only)                  |
| GET    | `/api/vpa`                 | yes  | List user's VPAs                             |
| POST   | `/api/vpa`                 | yes  | Create a new VPA (e.g., `myhandle@neocore`)    |
| GET    | `/api/vpa/resolve/{handle}`| yes  | Resolve VPA → beneficiary name (for preview) |
| POST   | `/api/transfer`            | yes  | Send money. Body: `{clientRef, toVpa, amountMinor, note}` |
| GET    | `/api/transactions`        | yes  | Recent transactions                          |

## Tests

```bash
cd backend
mvn test
```

The integration tests (`TransferServiceIT`) spin up a real Postgres via Testcontainers and verify:
- A successful transfer leaves a balanced ledger (Σdebit == Σcredit).
- Retrying the same `clientRef` does not double-debit.
- Insufficient balance is rejected cleanly.
- Under 10 concurrent transfers competing for the same balance, conservation holds
  (alice + bob always sum to the original 100 INR) and exactly the right number succeed.

## Schema

```
users         → people
vpa           → handles like "alice@neocore", many-per-user, one is primary
wallet        → cached balance per (user, currency)
txn           → one row per money movement, UNIQUE(client_ref) gives idempotency
ledger_entry  → two rows per txn: one DEBIT, one CREDIT
```

## Project layout

```
backend/
├── pom.xml
└── src/
    ├── main/java/io/neocore/upisim/
    │   ├── auth/        # registration, login, JWT issue
    │   ├── wallet/      # balance + pessimistic lock helper
    │   ├── vpa/         # virtual payment addresses
    │   ├── transfer/    # the heart: TransferService + double-entry ledger
    │   └── common/      # JWT filter, security config, error handling
    └── main/resources/
        ├── application.yml
        └── db/migration/V1__init.sql
frontend/                 # React app (scaffold pending)
docker-compose.yml
```

## What this is **not**

This is a learning/demo project. It is *not* a real payment system — there is no NPCI
integration, no bank settlement, no KYC, no two-factor auth, no fraud rules, no chargebacks.
The money is fake. Don't deploy it to handle real funds.
