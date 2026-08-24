# PayOS-Lite — Payment Orchestration Engine & Autonomous Banking OS

[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.2-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-blue.svg)](https://reactjs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue.svg)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-lightgrey.svg)](LICENSE)

> **PayOS-Lite** is an institutional-grade miniature real-time payment orchestration engine and embedded AI banking assistant, modeled on modern bank operating systems (such as Finzly's BankOS). It unifies payment execution across disparate payment rails (**ACH**, **RTP**, **Fedwire**), maintains an immutable **double-entry ledger**, guarantees **idempotency & concurrency safety**, runs real-time **AML/BSA fraud detection rules**, and embeds an autonomous **tool-calling AI agent**.

---

## 1. System Architecture

```
┌─────────────────────────────────────────────────────────────────────────┐
│                   React 18 + TypeScript SPA Frontend                    │
│   Dashboard  |  Transactions  |  Account Journal  |  AI Assistant Panel │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │ HTTP / REST (JSON)
┌────────────────────────────────────▼────────────────────────────────────┐
│                       Spring Boot 3.x Backend                           │
│                                                                         │
│  ┌───────────────────────────┐         ┌─────────────────────────────┐  │
│  │   TransactionController   │         │      AccountController      │  │
│  │   Idempotency Interceptor │         │      AnomalyController      │  │
│  └─────────────┬─────────────┘         └──────────────┬──────────────┘  │
│                │                                      │                 │
│  ┌─────────────▼──────────────────────────────────────▼──────────────┐  │
│  │                     LedgerService                                 │  │
│  │  • Strict Invariant Enforcement: SUM(DEBIT) == SUM(CREDIT)        │  │
│  │  • Atomic Journal Entry Creation & Running Balance Tracking       │  │
│  │  • BigDecimal Currency Math (No Floating-Point Imprecision)       │  │
│  └─────────────┬──────────────────────────────────────┬──────────────┘  │
│                │                                      │                 │
│  ┌─────────────▼─────────────┐         ┌──────────────▼──────────────┐  │
│  │   PaymentRailRouter       │         │   AnomalyDetectionService   │  │
│  │  • RTP (Instant 24/7/365) │         │  • Velocity Rule (Bursts)   │  │
│  │  • ACH (Batch Clearing)   │         │  • Round-Trip Loop Rule     │  │
│  │  • WIRE (Cutoff 17:00 ET) │         │  • High-Value CTR Threshold │  │
│  └───────────────────────────┘         └──────────────┬──────────────┘  │
│                                                       │                 │
│  ┌────────────────────────────────────────────────────▼──────────────┐  │
│  │             Autonomous AI Agent (Spring AI Engine)                │  │
│  │  @Tool getAccountBalance(accountId)                               │  │
│  │  @Tool searchTransactions(fromDate, toDate, min, max, rail...)    │  │
│  │  @Tool detectAnomalies(accountId, lookbackHours)                  │  │
│  │  @Tool draftComplianceNote(transactionId)                         │  │
│  │  • Pluggable LLM (OpenAI / Anthropic / Intelligent Deterministic) │  │
│  └─────────────────────────────────┬─────────────────────────────────┘  │
└────────────────────────────────────┼────────────────────────────────────┘
                                     │ JPA / Hibernate / Flyway
┌────────────────────────────────────▼────────────────────────────────────┐
│                       PostgreSQL 15 Database                            │
│   accounts | transactions | ledger_entries | idempotency_records        │
│   anomaly_flags | agent_interaction_logs                                │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Core Architectural & Design Decisions

### A. The Double-Entry Ledger Invariant
Unlike toy payment apps that simply add or subtract numbers from a single `balance` column, **PayOS-Lite enforces fundamental double-entry bookkeeping**:
1. **Zero-Sum Ledger Parity**: Every financial event creates at least two balanced entries: a `DEBIT` and a `CREDIT`.
2. **Hard Invariant Assertion**: In `LedgerService.postTransaction()`, the system calculates:
   $$\sum \text{Amount}_{\text{DEBIT}} \equiv \sum \text{Amount}_{\text{CREDIT}}$$
   If the debit sum does not equal the credit sum down to the exact cent, the service throws `LedgerImbalanceException` and triggers an immediate database rollback.
3. **Audit Trail & Running Balances**: Account balances are continuously verifiable against `SUM(Ledger Entries)`. Each entry captures the exact `runningBalance` immediately after posting.
4. **Monetary Precision**: All currency math uses Java `BigDecimal` with `RoundingMode.HALF_EVEN` (Banker's rounding) to prevent IEEE-754 floating-point inaccuracies.

### B. Strict Idempotency & Replay Protection
Payment networks are asynchronous and prone to network timeouts. If a client submits a transfer and times out, retrying must **never double-debit** the account:
- Every `POST /api/transactions` request strictly requires an `Idempotency-Key` HTTP header.
- The `IdempotencyService` computes a SHA-256 hash of the request payload and checks the `idempotency_records` table:
  - **Identical Key + Matching Payload**: Returns the previously cached HTTP status code and response body immediately without reprocessing.
  - **Identical Key + Different Payload**: Rejects the request with HTTP `409 Conflict` (`IdempotencyConflictException`).
  - **New Key**: Executes the transaction within a database transaction, saves the result snapshot, and returns HTTP `201 Created`.

### C. Concurrency Safety & Optimistic Locking
- The `Account` entity employs JPA `@Version` optimistic locking to prevent lost updates during concurrent operations.
- Under high-volume concurrency tests (firing 10+ simultaneous transfer threads against the same account), account balance integrity is guaranteed without deadlocks or race conditions.

### D. Multi-Rail Strategy Pattern
Payment rails have genuinely different settlement mechanics:
- **RTP (Real-Time Payments)**: Settles synchronously within milliseconds, 24/7/365. Transactions transition immediately to `SETTLED`.
- **ACH (Automated Clearing House)**: Modeled after NACHA/FedACH batch windows. Transactions are created in `PENDING` status and are processed in batch cycles via a `@Scheduled` background job or on-demand trigger.
- **WIRE (Fedwire)**: High-value gross settlement with an operating cutoff window (17:00 ET). Transactions submitted before cutoff settle same-day; transactions submitted after cutoff are queued for next business day settlement.

### E. AI Agent Architecture (Spring AI Tool-Calling)
The AI Assistant is not a generic chatbot wrapper; it is an **autonomous tool-calling agent** grounded strictly in real database queries:
- **`getAccountBalance`**: Queries live account balances and metadata.
- **`searchTransactions`**: Multi-dimensional search across rails, amounts, and statuses.
- **`detectAnomalies`**: Executes real fraud & velocity rules (burst detection, round-trip cycling, CTR threshold).
- **`draftComplianceNote`**: Drafts a structured BSA/AML compliance memorandum grounded exclusively in verified transaction, ledger, and anomaly records.
- **Pluggability**: Seamlessly supports OpenAI, Anthropic, or an autonomous deterministic fallback engine when API keys are not configured.
- **Full Transparency**: Every query records tool invocations and outputs to `AgentInteractionLog` and displays tool-call badges in the UI (`@Tool searchTransactions()`, `@Tool detectAnomalies()`).

---

## 3. Database Schema (Flyway Migrations)

```sql
accounts (
    id UUID PRIMARY KEY,
    account_number VARCHAR(32) UNIQUE NOT NULL,
    owner_name VARCHAR(100) NOT NULL,
    account_type VARCHAR(20) NOT NULL, -- CHECKING, SAVINGS, VIRTUAL
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    version BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

transactions (
    id UUID PRIMARY KEY,
    request_key VARCHAR(128) UNIQUE NOT NULL, -- Idempotency Key
    from_account_id UUID REFERENCES accounts(id),
    to_account_id UUID REFERENCES accounts(id),
    amount NUMERIC(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    rail VARCHAR(20) NOT NULL, -- ACH, RTP, WIRE
    status VARCHAR(20) NOT NULL, -- PENDING, PROCESSING, SETTLED, FAILED
    type VARCHAR(20) NOT NULL, -- TRANSFER, DEPOSIT, WITHDRAWAL
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    settled_at TIMESTAMP WITH TIME ZONE,
    failure_reason VARCHAR(500)
);

ledger_entries (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL,
    account_id UUID NOT NULL,
    entry_type VARCHAR(10) NOT NULL, -- DEBIT, CREDIT
    amount NUMERIC(19, 2) NOT NULL,
    running_balance NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

idempotency_records (
    idempotency_key VARCHAR(128) PRIMARY KEY,
    request_hash VARCHAR(128) NOT NULL,
    response_status INT NOT NULL,
    response_body TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

anomaly_flags (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL,
    flag_type VARCHAR(30) NOT NULL, -- VELOCITY, ROUND_TRIP, LARGE_AMOUNT, UNUSUAL_TIME
    severity VARCHAR(20) NOT NULL, -- LOW, MEDIUM, HIGH
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

agent_interaction_logs (
    id UUID PRIMARY KEY,
    query VARCHAR(2000) NOT NULL,
    tools_invoked TEXT,
    response TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

---

## 4. Quick Start & Execution Guide

### Prerequisites
- **Docker & Docker Compose** OR
- **Java 17+ / Maven 3.9+** & **Node.js 18+** & **PostgreSQL 15**

---

### Option 1: Docker Compose (One-Command Startup)

```bash
# 1. Clone repository and navigate to project root
cd banking-os

# 2. Start PostgreSQL, Backend, and Frontend containers
docker-compose up --build
```

- **Frontend App**: [http://localhost:3000](http://localhost:3000) (or `http://localhost:5173` in dev mode)
- **Backend REST API**: [http://localhost:8080](http://localhost:8080)
- **OpenAPI / Swagger UI**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **API Docs Spec**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

---

### Option 2: Local Development Setup

#### 1. Start PostgreSQL
```bash
docker run --name payos-postgres -e POSTGRES_DB=payos_db -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:15-alpine
```

#### 2. Run Backend
```bash
cd backend
mvn clean spring-boot:run
```

#### 3. Run Frontend
```bash
cd frontend
npm install
npm run dev
```

---

## 5. API Reference & Example Requests

### 1. Create a New Account
```bash
curl -X POST http://localhost:8080/api/accounts \
  -H "Content-Type: application/json" \
  -d '{
    "ownerName": "Fintech Horizon Capital",
    "accountType": "CHECKING",
    "currency": "USD",
    "initialDeposit": 100000.00
  }'
```

### 2. Initiate Real-Time Transfer (RTP)
> **Note**: The `Idempotency-Key` header is required.
```bash
curl -X POST http://localhost:8080/api/transactions \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: IDEM-RTP-DEMO-001" \
  -d '{
    "fromAccountId": "a1b2c3d4-0001-4000-8000-000000000001",
    "toAccountId": "a1b2c3d4-0003-4000-8000-000000000003",
    "amount": 2500.00,
    "currency": "USD",
    "rail": "RTP",
    "type": "TRANSFER"
  }'
```

### 3. Test Idempotency Replay (Re-run same command)
```bash
# Executing the exact same request returns the cached 201 snapshot without duplicate ledger postings!
curl -X POST http://localhost:8080/api/transactions \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: IDEM-RTP-DEMO-001" \
  -d '{
    "fromAccountId": "a1b2c3d4-0001-4000-8000-000000000001",
    "toAccountId": "a1b2c3d4-0003-4000-8000-000000000003",
    "amount": 2500.00,
    "currency": "USD",
    "rail": "RTP",
    "type": "TRANSFER"
  }'
```

### 4. Initiate Batched ACH Transfer
```bash
curl -X POST http://localhost:8080/api/transactions \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: IDEM-ACH-DEMO-002" \
  -d '{
    "fromAccountId": "a1b2c3d4-0001-4000-8000-000000000001",
    "toAccountId": "a1b2c3d4-0004-4000-8000-000000000004",
    "amount": 1500.00,
    "currency": "USD",
    "rail": "ACH",
    "type": "TRANSFER"
  }'
```

### 5. Trigger ACH Batch Clearing
```bash
curl -X POST http://localhost:8080/api/transactions/batch/settle-ach
```

### 6. Inspect Paginated Account Double-Entry Ledger
```bash
curl -X GET "http://localhost:8080/api/accounts/a1b2c3d4-0001-4000-8000-000000000001/ledger?page=0&size=10"
```

### 7. Query Autonomous AI Agent
```bash
curl -X POST http://localhost:8080/api/agent/query \
  -H "Content-Type: application/json" \
  -d '{
    "query": "Detect anomalies on account ACC-10001 and draft a compliance memo for high value transfers"
  }'
```

---

## 6. Testing & Quality Verification

Run the full automated test suite:

```bash
cd backend
mvn test
```

### Verified Test Suites:
1. `LedgerServiceTest`:
   - Validates `SUM(DEBIT) == SUM(CREDIT)` balance invariant.
   - Asserts `LedgerImbalanceException` and database rollback on unbalanced postings.
   - Verifies `BigDecimal` rounding and precision.
   - Verifies insufficient funds enforcement.
2. `IdempotencyTest`:
   - Verifies duplicate key snapshot caching and zero double-debiting.
   - Verifies rejection of conflicting payload hash reuse (`IdempotencyConflictException`).
3. `ConcurrencyTransferTest`:
   - Spawns multi-threaded simultaneous transfers against the same account using `ExecutorService` and `CountDownLatch`.
   - Asserts mathematical balance integrity and ledger parity without lost updates.
4. `PaymentRailProcessorTest`:
   - Validates RTP instant settlement, ACH batch simulation, and Wire cutoff calculations.
5. `AnomalyDetectionServiceTest`:
   - Verifies velocity burst detection, round-trip cycling, and CTR large-amount threshold rules.
6. `AgentToolsTest`:
   - Validates tool execution (`getAccountBalance`, `searchTransactions`, `detectAnomalies`, `draftComplianceNote`).
7. `TransactionControllerIntegrationTest`:
   - Tests REST HTTP status codes, headers, and validations using MockMvc.

---

## 7. 90-Second Interview Demo Flow

When demonstrating **PayOS-Lite** in an engineering interview, follow this concise flow:

1. **Dashboard Overview** (`http://localhost:3000`):
   - Highlight live balances across checking, savings, and virtual accounts.
   - Point out that every balance is backed by immutable double-entry ledger entries.
2. **Instant RTP Transfer**:
   - Go to **New Transfer** -> Send `$500.00` from `Acme Corp` to `John Doe` via **RTP**.
   - Note the immediate `SETTLED` status and sub-second dual journal entry creation.
3. **Idempotency Proof**:
   - Without changing the `Idempotency-Key`, hit **Execute** again.
   - Show that the response returns the cached snapshot without double-debiting the sender.
4. **ACH Batch Clearing Simulation**:
   - Initiate a transfer via **ACH** -> show that status is `PENDING`.
   - Click **Trigger ACH Batch Clearing** -> show that status transitions to `SETTLED` and entries post to the ledger.
5. **Double-Entry Ledger Audit**:
   - Navigate to **Accounts & Ledger** -> click `Acme Corp`.
   - Inspect the sequence of `DEBIT` and `CREDIT` entries with running balances, proving derived balance parity.
6. **Autonomous AI Agent in Action**:
   - Switch to **AI Assistant** tab.
   - Click: *"Detect anomalies on account ACC-10001 and draft a compliance note"*.
   - Point out the **transparent tool invocation badges** (`@Tool detectAnomalies`, `@Tool draftComplianceNote`) proving real database execution rather than LLM hallucination.
