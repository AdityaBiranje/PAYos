# PayOS-Lite Implementation Plan

PayOS-Lite is a production-grade miniature real-time payment orchestration engine with an embedded AI agent, modeled on modern bank operating systems (e.g., Finzly's BankOS). It features multi-rail routing (ACH, RTP, WIRE), an immutable double-entry ledger, strict idempotency enforcement, optimistic/pessimistic concurrency safety, automated rule-based anomaly detection, and a tool-calling AI agent grounded directly in transactional and ledger data.

---

## 1. Architecture & Component Design

```
┌─────────────────────────────────────────────────────────────┐
│                    React 18 + TypeScript SPA                │
│  Dashboard | Transactions | Ledger Journal | AI Assistant  │
└──────────────────────────────┬──────────────────────────────┘
                               │ REST / JSON (HTTP)
┌──────────────────────────────▼──────────────────────────────┐
│                  Spring Boot 3.x Backend                     │
│                                                             │
│  ┌─────────────────────────┐  ┌──────────────────────────┐  │
│  │   TransactionController │  │     AccountController    │  │
│  │   Idempotency Filter    │  │     LedgerController     │  │
│  └────────────┬────────────┘  └────────────┬─────────────┘  │
│               │                            │                │
│  ┌────────────▼────────────────────────────▼─────────────┐  │
│  │               LedgerService                           │  │
│  │  - Double-entry balance invariant (DEBIT == CREDIT)   │  │
│  │  - Running balance calculation & audit log            │  │
│  └────────────┬────────────────────────────┬─────────────┘  │
│               │                            │                │
│  ┌────────────▼────────────┐  ┌────────────▼─────────────┐  │
│  │   PaymentRailProcessor  │  │   AnomalyDetectionService│  │
│  │   - RTP (Instant 24/7)  │  │   - Velocity Rule        │  │
│  │   - ACH (Batch/Interval)│  │   - Round-Trip Loop Rule │  │
│  │   - WIRE (Cutoff Window)│  │   - Large Amount Rule    │  │
│  └─────────────────────────┘  └────────────┬─────────────┘  │
│                                            │                │
│  ┌─────────────────────────────────────────▼─────────────┐  │
│  │   Spring AI AgentService                              │  │
│  │   @Tool getAccountBalance                             │  │
│  │   @Tool searchTransactions                            │  │
│  │   @Tool detectAnomalies                               │  │
│  │   @Tool draftComplianceNote                           │  │
│  │   Pluggable OpenAI / Anthropic / Fallback Model       │  │
│  └──────────────────────────┬────────────────────────────┘  │
└─────────────────────────────┼───────────────────────────────┘
                              │ Spring Data JPA / Flyway
┌─────────────────────────────▼───────────────────────────────┐
│                 PostgreSQL 15 Database                      │
│   accounts | transactions | ledger_entries | anomaly_flags │
│   idempotency_keys | agent_interaction_logs                 │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. Proposed Changes & Implementation Steps

### Backend (`/backend`)
1. **Build Configuration (`pom.xml`)**:
   - Java 17 / 21 compatibility with Spring Boot 3.3.x.
   - Dependencies: `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `flyway-core`, `postgresql`, `h2` (for fast unit testing), `springdoc-openapi-starter-webmvc-ui`, `spring-ai-openai-spring-boot-starter` (pluggable), `spring-ai-anthropic-spring-boot-starter`, `testcontainers`.
2. **Domain Entities & Enums**:
   - `Account`: `id`, `accountNumber`, `ownerName`, `accountType` (`CHECKING`, `SAVINGS`, `VIRTUAL`), `currency`, `balance` (`BigDecimal`), `version` (`@Version`), `status` (`ACTIVE`, `FROZEN`, `CLOSED`), `createdAt`.
   - `Transaction`: `id`, `requestKey` (unique), `fromAccountId`, `toAccountId`, `amount`, `currency`, `rail` (`ACH`, `RTP`, `WIRE`), `status` (`PENDING`, `PROCESSING`, `SETTLED`, `FAILED`, `REJECTED`), `type` (`TRANSFER`, `DEPOSIT`, `WITHDRAWAL`), `createdAt`, `settledAt`, `failureReason`.
   - `LedgerEntry`: `id`, `transactionId`, `accountId`, `entryType` (`DEBIT`, `CREDIT`), `amount` (`BigDecimal`), `runningBalance` (`BigDecimal`), `createdAt`.
   - `IdempotencyRecord`: `idempotencyKey`, `requestHash`, `responseStatus`, `responseBody`, `createdAt`, `lockedAt`.
   - `AnomalyFlag`: `id`, `transactionId`, `flagType` (`VELOCITY`, `ROUND_TRIP`, `LARGE_AMOUNT`, `UNUSUAL_TIME`), `severity` (`LOW`, `MEDIUM`, `HIGH`), `reason`, `status` (`OPEN`, `REVIEWED`, `DISMISSED`), `createdAt`.
   - `AgentInteractionLog`: `id`, `query`, `toolsInvoked` (JSON), `response`, `createdAt`.
3. **Core Services**:
   - `LedgerService`:
     - Creates balanced pair of `LedgerEntry` objects (1 DEBIT on sender, 1 CREDIT on receiver, or account vs settlement pool for deposit/withdrawal).
     - Strict validation: `SUM(DEBIT) == SUM(CREDIT)` invariant before persistence; throws `LedgerImbalanceException` and triggers transaction rollback otherwise.
     - Updates account balances accurately using `BigDecimal.setScale(2, RoundingMode.HALF_EVEN)`.
   - `PaymentRailProcessor` (Strategy Pattern):
     - `PaymentRailProcessor` interface (`process`, `settlementTime`, `isWithinCutoff`).
     - `RtpRailProcessor`: Instant, synchronous 24/7 settlement (`SETTLED` immediately).
     - `AchRailProcessor`: Queued batch processing (`PENDING` -> batch settlement runner via `@Scheduled` or on-demand trigger).
     - `WireRailProcessor`: Validates cut-off time (e.g. 17:00 ET / UTC) and settles same-day if before cutoff or next business day if after.
     - `PaymentRailRouter`: Strategy registry injecting appropriate processor by rail type.
   - `IdempotencyService`:
     - Intercepts requests with `Idempotency-Key` header.
     - Returns cached snapshot if duplicate key is presented with identical parameters.
     - Rejects conflicting payload reuse.
   - `AnomalyDetectionService`:
     - Velocity rule: Detects > N transactions in X minutes for an account.
     - Round-trip rule: Detects cycling of funds (A -> B -> A) within time window.
     - Large-amount rule: Flags transfers exceeding threshold ($10,000+).
   - `AgentService` & `@Tool` Definitions:
     - `getAccountBalance(accountId)`
     - `searchTransactions(...)`
     - `detectAnomalies(accountId, lookbackHours)`
     - `draftComplianceNote(transactionId)`
     - Spring AI tool calling orchestration with deterministic fallback if no external API key is supplied.
4. **Controllers & DTOs**:
   - `AccountController`: `POST /api/accounts`, `GET /api/accounts/{id}`, `GET /api/accounts/{id}/ledger` (paginated).
   - `TransactionController`: `POST /api/transactions` (with `Idempotency-Key` header), `GET /api/transactions/{id}`, `GET /api/transactions`, `POST /api/transactions/batch/settle-ach`.
   - `AnomalyController`: `GET /api/anomalies`, `POST /api/anomalies/scan/{accountId}`.
   - `AgentController`: `POST /api/agent/query`.
   - Global `@RestControllerAdvice` error handling.
5. **Database Migrations (Flyway)**:
   - `V1__init_schema.sql`: Tables, indexes, constraints, foreign keys.
   - `V2__seed_initial_accounts.sql`: Pre-populated test accounts and historical transactions for immediate out-of-the-box demoing.

---

### Frontend (`/frontend`)
1. **React 18 + TypeScript + Vite + TailwindCSS Setup**:
   - Navigation bar with branding, live status, and rail indicators.
2. **Key Views**:
   - **Dashboard**: Account cards with live balances, currency formatting, quick action buttons, transaction velocity chart, and recent transaction table.
   - **Transactions Explorer**: Full filterable grid (by rail, status, date range, account) with rail badges and status indicators.
   - **Account Detail & Ledger**: Drill-down into ledger entries with DEBIT/CREDIT journal entries, running balance, and double-entry transaction linking.
   - **New Transaction**: Transfer initiator with rail selector (explaining RTP instant vs ACH batch vs Wire cutoff), balance checking, and idempotency key generator.
   - **AI Assistant**: Conversational agent panel with query suggestions ("Check balance for...", "Scan account for velocity anomalies", "Draft compliance report for transaction X"), tool call execution badges (`@Tool searchTransactions`, `@Tool detectAnomalies`), and structured data display.
   - **Compliance & Anomalies**: Flagged transaction queue, severity tags, reason details, and compliance note viewer.

---

### Containerization & DevEx
1. `docker-compose.yml`: Multi-stage Dockerfiles for backend (Spring Boot) and frontend (Nginx/Vite) + PostgreSQL 15 container.
2. `.env.example`: Config documentation for database credentials, LLM API keys (`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `SPRING_AI_PROVIDER`), and ports.
3. Complete `README.md` with architecture diagrams, deep-dive design rationale for double-entry and idempotency, API curl examples, and interview demo walkthrough.

---

## 3. Verification Plan

### Automated Tests
1. **LedgerServiceTest**:
   - Verify DEBIT + CREDIT balance invariant.
   - Verify exception and rollback on unbalanced ledger post.
   - Verify BigDecimal precision and no floating-point inaccuracies.
2. **IdempotencyTest**:
   - Verify duplicate `Idempotency-Key` returns cached response without duplicate ledger entries.
   - Verify different idempotency keys create separate transactions.
3. **ConcurrencyTest**:
   - Concurrent multi-threaded transfers against the same account using `ExecutorService` / `CountDownLatch`.
   - Assert account final balance matches expected sum of ledger entries without data race or phantom updates.
4. **PaymentRailProcessorTest**:
   - Verify RTP instant settlement.
   - Verify ACH deferred batch settlement.
   - Verify Wire cutoff window logic.
5. **AnomalyDetectionTest**:
   - Verify velocity, round-trip, and large-amount detection rules.
6. **Frontend Verification**:
   - Run `npm run build` and `npm run lint` / TypeScript check to ensure zero build errors.

### Manual Verification Flow (Interview Demo Flow)
1. Launch app with Docker Compose or local maven + npm.
2. Open Dashboard (`http://localhost:5173`) and view accounts with seeded balances.
3. Initiate an instant RTP transfer -> verify immediate `SETTLED` state and two balanced ledger entries.
4. Initiate an ACH transfer -> verify `PENDING` state, trigger batch settlement, verify update to `SETTLED`.
5. Initiate a high-frequency transfer or large-amount transfer -> verify it triggers an Anomaly Flag.
6. In AI Assistant panel, ask: *"Detect any suspicious activity on account ACC-1001 and explain why"* -> watch agent invoke `@Tool detectAnomalies` and `@Tool draftComplianceNote` with transparent badge output.
