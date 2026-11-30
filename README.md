# Billing Ledger Service

A portfolio project exploring one important payments problem: how can a billing service safely record a payment when clients retry requests and systems can fail partway through a database write?

## The real-world problem this project models

Imagine an online merchant collects a synthetic invoice payment. The merchant sends the request, but a network timeout hides the response. The client retries. If the service treats that retry as a new payment, the customer may be charged twice. If the database stores the payment but fails before writing its accounting entries, the payment record and ledger disagree. A later reconciliation then has no reliable source of truth.

This project demonstrates how to make that operation safer: a client-supplied idempotency key identifies a logical request, a request hash detects key reuse with different payment details, and one database transaction records the payment, balanced debit/credit ledger entries, and an outbox event together. Replaying the same request returns the original result instead of posting again. All example accounts, invoices and amounts are synthetic; this project is not an employer system and makes no claim of regulatory compliance.

## What this repository is building

The first milestone is `feat: post a payment to the ledger`. It establishes the payment write path and tests the correctness rules before expanding into queries, event replay, reconciliation, or a UI. The project status table near the end shows the portfolio sequence: this repository is in progress and the remaining projects are pending.

### Initial API concept

`POST /api/v1/payments` accepts an `Idempotency-Key` header and a JSON body containing `accountId`, `invoiceId`, `amount`, and `currency`. A first valid request returns `201 Created` with a payment identifier and status. Repeating the same key and same canonical request returns the original result without new ledger entries. Reusing the key with different request content returns `409 Conflict`. Invalid amounts, currencies, accounts, or invoices are rejected without partial writes.

The exact wire response and persistence behavior will be verified as the API implementation and integration tests are completed. No production financial data is used.

## Technology stack

The planned stack follows the project brief: Java 21 and Spring Boot 3 for the application; Gradle Wrapper and separate domain, application, and API modules; MySQL, Spring Data JPA/Hibernate, and Flyway for transactional persistence and schema evolution; REST for payment posting; JUnit 5 and Mockito for focused tests; Testcontainers and Docker Compose for real MySQL integration checks. DGS GraphQL reads and Kafka event delivery are later milestones, not prerequisites for the first payment write path.

Technologies are introduced when they solve a demonstrated need. For the first milestone, relational transactions are the consistency boundary; Kafka is not used to make the ledger write itself atomic.

## Data integrity invariants

- Monetary values use decimal precision and an explicit ISO currency code; binary floating-point is not used for money.
- A payment is posted at most once for an idempotency key and matching request hash.
- A reused idempotency key with different payment details is a conflict, not a new payment.
- Every posted payment creates balanced debit and credit ledger entries.
- Payment, ledger entries, and the outbox row commit or roll back together.
- Synthetic fixtures only; no card numbers, real customer data, credentials, or employer-owned information.

## Project portfolio status

| Repository | Status | Purpose |
|---|---|---|
| `billing-ledger-service` | In progress | Idempotent payments, balanced ledger posting, reconciliation |
| `automation-control-plane` | Pending | Durable job orchestration with a constrained Python worker |
| `iot-inventory-microservices` | Pending | Idempotent device telemetry and inventory movements |
| `dataset-reliability-catalog` | Pending | Dataset ownership, lineage, and freshness visibility |
| `openbao-workload-identity-lab` | Pending | Workload identity, short-lived credentials, and recovery drills |

## Planned milestones

1. `feat: post a payment to the ledger` — payment API, validation, idempotency, balanced entries, outbox, and duplicate/conflict/concurrency/rollback tests.
2. `feat: expose invoice and account GraphQL queries` — DGS-backed reads and pagination.
3. `feat: publish and replay billing events` — Kafka publication from the outbox and deduplicated consumers.
4. `feat: reconcile statements and add the Angular console` — synthetic statement import and review UI.
5. `ci: verify billing correctness and release gates` — reproducible checks and database integration suite.

## Build and test

Requires Java 21 and Docker for MySQL integration tests. Start local MySQL with `docker compose up -d mysql` (the Compose file uses dummy local-only credentials). For another environment, set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; do not commit secret values. From the repository root, run:

```shell
./gradlew check
```

On Windows PowerShell, use `gradlew.bat check` once the Gradle wrapper is present. Integration tests require the Docker daemon. The current implementation status and verified commands are recorded in `docs/ai/CURRENT_STATE.md`; do not interpret planned checks as passed checks.

## Scope and limitations

This is an educational portfolio service, not a payment processor, bank, accounting product, or compliance certification. It does not authorize, settle, or move funds. The demo models internal recording of a synthetic payment. Production systems need security, access control, operational procedures, legal/accounting review, and a broader failure analysis not represented here.

## License

No license has been selected yet. Until one is added, standard copyright restrictions apply; do not assume the code is licensed for reuse.