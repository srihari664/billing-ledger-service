# Project context

## Purpose

Build a portfolio demonstration of reliable internal payment recording. The specific modeled incident is a request timing out after a client submits a payment: a retry can create a duplicate, while a partial persistence failure can leave the payment and accounting ledger inconsistent. The project shows how idempotency and one transactional write of the payment, balanced double-entry records, and outbox event can address these failure modes.

This is a synthetic educational service. It does not process, authorize, or settle money and is not an employer system or compliance claim.

## Audience and story

A reviewer should be able to understand the business failure, reproduce a retry, and see how the service avoids creating a second logical payment. The README must distinguish implemented behavior from planned design. Demo data uses fictional account and invoice identifiers only.

## Planned stack

Java 21, Spring Boot 3, Gradle multi-module (`domain`, `application`, `api`), MySQL, Spring Data JPA/Hibernate, Flyway, REST, JUnit 5, Mockito, Testcontainers, and Docker Compose. DGS GraphQL and Kafka are planned later only when the query/event milestones need them.

## First milestone acceptance criteria

- A valid synthetic payment creates one payment and balanced ledger entries.
- Repeating the same idempotency key and same canonical request returns the original payment without additional writes.
- Reusing that key with different request content returns a conflict.
- Concurrent same-key requests cannot double-post.
- Payment, ledger entries, and outbox event persist or roll back together.
- Amounts use exact decimal arithmetic and an explicit currency; zero/negative amounts are rejected.
- Tests verify the behavior against MySQL, not only mocks.

## Status

The project is in progress. The scaffold exists; the persistence/idempotency implementation and integration acceptance tests remain incomplete. See `CURRENT_STATE.md`.
