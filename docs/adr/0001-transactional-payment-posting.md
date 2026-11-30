# ADR 0001: Record a payment and ledger effects in one database transaction

- Status: Accepted for the first milestone
- Date: 2026-11-30

## Context

A client may time out after submitting a payment and retry without knowing whether the first request committed. Writing the payment, ledger entries, and event independently permits partial state. A retry may also duplicate the financial record.

## Decision

Use MySQL as the source of truth for the first write path. Persist the payment, balanced debit/credit ledger entries, and outbox event in one local database transaction. Enforce idempotency with a unique request key and a canonical request hash. Return the original result for an identical retry and reject a key reused for a different request.

## Consequences

This keeps the critical consistency boundary inside one relational transaction and avoids requiring Kafka to make the initial write atomic. Outbox publication can be added later without a dual-write gap. Correctness still depends on careful handling of concurrent unique-key conflicts and transaction rollback; integration tests against MySQL are required. This design does not make external card/bank authorization atomic and does not process real funds.

## Alternatives considered

- Publish directly to Kafka before committing the payment: rejected because a later database failure could leave an event for a payment that was never recorded.
- Write the payment, ledger, and event separately: rejected because partial writes can leave inconsistent records.
- Use binary floating point for amounts: rejected because decimal currency arithmetic requires explicit precision.
- Add GraphQL and Kafka to the first milestone: deferred because neither is needed to establish the payment-posting consistency invariant.

## Revisit when

The service spans multiple write databases or requires external payment authorization. At that point, model distributed outcomes, compensation, and reconciliation explicitly rather than claiming a local database transaction covers remote side effects.
