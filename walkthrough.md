# PayOS-Lite — Implementation & Validation Walkthrough

PayOS-Lite has been built end-to-end according to the architecture, domain model, multi-rail settlement strategies, double-entry ledger invariants, idempotency guarantees, and AI agent requirements.

---

## 1. System Architecture & Components Implemented

### Backend (`/backend`)
- **Technology Stack**: Java 17, Spring Boot 3.3.2, Spring Data JPA, PostgreSQL 15, Flyway, Springdoc OpenAPI (Swagger UI), JUnit5, Mockito, AssertJ.
- **Double-Entry Ledger Engine (`LedgerService`)**:
  - Enforces the non-negotiable invariant $\sum \text{DEBIT} \equiv \sum \text{CREDIT}$ on every transaction.
  - Automatically calculates and stores running balances per account.
  - Strict `BigDecimal` monetary precision with banker's rounding (`HALF_EVEN`).
- **Idempotency Engine (`IdempotencyService`)**:
  - Requires `Idempotency-Key` header on all payment transactions.
  - Computes SHA-256 hash of the request body and returns cached snapshots on retried keys without double-debiting.
  - Throws `IdempotencyConflictException` (HTTP 409) if the same key is reused with a different payload.
- **Payment Rail Strategy Engine (`service/rail/`)**:
  - `RtpRailProcessor`: Synchronous instant settlement (24/7/365).
  - `AchRailProcessor`: Queued batch processing (`PENDING` state) with periodic `@Scheduled` and on-demand clearing.
  - `WireRailProcessor`: Fedwire cutoff window logic (17:00 ET) supporting same-day and next business day settlement.
- **Risk & Anomaly Detection Engine (`AnomalyDetectionService`)**:
  - **Velocity Rule**: Flags burst transactions (> 3 txns in 5 mins).
  - **Round-Trip Rule**: Flags funds cycling between accounts (A $\rightarrow$ B $\rightarrow$ A within 30 mins).
  - **Large-Amount Threshold**: Flags high-value transfers $\ge \$10,000.00$.
  - **Unusual-Time Rule**: Flags off-hours transactions (01:00–04:00 UTC).
- **Spring AI Agent Service (`AgentService` & `AgentTools`)**:
  - Grounded directly against live repository queries.
  - Tools implemented: `getAccountBalance`, `searchTransactions`, `detectAnomalies`, `draftComplianceNote`.
  - Transparent execution logging to `AgentInteractionLog`.
  - Pluggable OpenAI / Anthropic / Intelligent Deterministic Fallback engine.
- **Database Migrations (Flyway)**:
  - `V1__init_schema.sql`: Complete DDL schema, UUID keys, and performance indexes.
  - `V2__seed_initial_data.sql`: Seed accounts and balanced ledger entries for immediate out-of-the-box demoing.

---

### Frontend (`/frontend`)
- **Technology Stack**: React 18, TypeScript, Vite, TailwindCSS, TanStack Query (React Query), Lucide Icons, Recharts.
- **Pages**:
  1. **Dashboard**: Financial KPIs, total institution liquidity, volume by payment rail chart, live account balances, and recent transaction activity feed.
  2. **Transactions Explorer**: Multi-dimensional filtering by payment rail (RTP, ACH, WIRE), status (SETTLED, PENDING, FAILED), and one-click manual ACH batch clearing trigger.
  3. **Accounts & Double-Entry Ledger Journal**: Full drill-down displaying individual debit/credit postings, running balances, and verified derived balance parity. Includes modal to provision new checking, savings, or virtual accounts.
  4. **New Transfer**: Fund transfer initiator with rail explanations, real-time balance validation, and idempotency key regeneration.
  5. **Compliance & Risk Queue**: Active anomaly flags, severity indicators (`HIGH`, `MEDIUM`, `LOW`), risk rationales, and targeted account scanning.
  6. **AI Assistant Panel**: Conversational banking assistant displaying **transparent tool invocation badges** (`@Tool detectAnomalies()`, `@Tool draftComplianceNote()`), formatted BSA/AML compliance memorandums, and structured data outputs.

---

### Infrastructure & Containerization
- **`docker-compose.yml`**: One-command orchestration bringing up PostgreSQL 15, the Spring Boot backend, and the Vite/Nginx frontend.
- **`backend/Dockerfile`**: Multi-stage container build with Eclipse Temurin JRE 17.
- **`frontend/Dockerfile` & `frontend/nginx.conf`**: Multi-stage container build with Nginx reverse proxy.
- **`.env.example`**: Clean environment variable documentation.

---

## 2. Test Verification & Results

### Automated Backend Tests (Maven + JUnit5 + Mockito)
Executed `./mvnw test` with **100% pass rate across 20 test cases**:

| Test Suite | Tests Run | Result | Description |
|---|---|---|---|
| `LedgerServiceTest` | 4 | PASSED | Proves double-entry parity, rejection of unbalanced posts, insufficient balance guard, and BigDecimal precision. |
| `IdempotencyTest` | 3 | PASSED | Proves snapshot caching on duplicate key, zero double-debiting, and conflict rejection on mismatched payload. |
| `ConcurrencyTransferTest` | 1 | PASSED | Spawns 10 multi-threaded transfer workers firing simultaneously; asserts mathematical balance integrity and derived ledger parity. |
| `PaymentRailProcessorTest` | 3 | PASSED | Tests synchronous RTP execution, ACH batch queuing, and Fedwire cutoff window logic. |
| `AnomalyDetectionServiceTest` | 3 | PASSED | Validates velocity burst, round-trip cycling, and large-amount CTR threshold rules. |
| `AgentToolsTest` | 2 | PASSED | Validates live account balance retrieval and grounded BSA/AML compliance note generation. |
| `TransactionControllerIntegrationTest` | 4 | PASSED | Validates REST API contracts, 400 Bad Request on missing `Idempotency-Key`, RTP settlement, and paginated ledger journal endpoint. |

**Total Test Results**: `Tests run: 20, Failures: 0, Errors: 0, Skipped: 0` (Build Time: ~4.2s).

---

### Frontend Build Verification
Executed `npm run build` with **TypeScript check and Vite bundle creation**:
- `✓ 2416 modules transformed`
- `✓ built in 1.54s` with zero type errors.

---

## 3. How to Run the Project

### Option 1: Using Docker Compose
```bash
docker-compose up --build
```
- Frontend UI: `http://localhost:3000`
- Backend API: `http://localhost:8080`
- Swagger UI Docs: `http://localhost:8080/swagger-ui.html`

### Option 2: Local Development
```bash
# 1. Start PostgreSQL (e.g. via Docker)
docker run --name payos-postgres -e POSTGRES_DB=payos_db -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:15-alpine

# 2. Run Backend
cd backend
./mvnw clean spring-boot:run

# 3. Run Frontend
cd ../frontend
npm run dev
```
