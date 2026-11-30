# Current state

Updated: 2026-11-30

## Project status

`billing-ledger-service` is in progress. The other portfolio repositories are pending; see the root README project status table.

## Completed in this initial scaffold

- Added a public-facing README describing the modeled payment-retry/partial-write problem and synthetic-data boundaries.
- Added Java 21 Gradle multi-module build configuration for `domain`, `application`, and `api`.
- Added exact-decimal currency-aware `Money` primitive and basic domain/application unit tests.
- Added an initial payment REST request/response shape and controller slice test.
- Added an initial MySQL Flyway schema for accounts, invoices, payments, ledger entries, and outbox events.

## Not implemented yet

- No production/test persistence adapter implements `PaymentPostingPort`.
- Idempotency key hashing, duplicate replay, conflicting-payload handling, transaction boundary, account/invoice lookup, and atomic persistence are not implemented.
- No runtime ledger-balancing guarantee exists yet; balancing must be enforced by the posting implementation and verified through integration tests.
- Database integration tests, concurrent-posting tests, rollback tests, outbox dispatch, and Gradle wrapper are not yet present. A local MySQL Docker Compose file is present but has not been executed.

The controller test is a mocked API-slice test; it does not prove persistence or posting correctness. Do not describe the payment-posting milestone as complete until those behaviors are implemented and tested against MySQL.

## Validation

- Environment discovered: Java 21.0.5, Maven 3.9.9, Git 2.47.1; Gradle and `gh` are not on PATH.
- Offline Gradle 9.8.1 test run passed for `:domain:test` and `:application:test` using the existing user cache; no project dependencies were downloaded by this run.
- Full `test` failed at `:api:compileJava` because required Spring/Jakarta API dependencies are not available in the offline cache. No dependency download was attempted.
- No Gradle Wrapper has been added yet; the offline test command used the preinstalled cached Gradle distribution directly.
- The MySQL integration suite cannot run until Docker is available and the DB adapter/test setup is implemented.
- No public GitHub push has been performed from this workspace.

## Next steps

1. Add Gradle Wrapper using an approved, verified Gradle distribution; do not commit an unverified wrapper binary.
2. Implement canonical request hashing and persistence adapter with unique-key race handling inside a single transaction.
3. Seed synthetic account/invoice integration fixtures and test first post, exact replay, conflicting replay, concurrent request race, balanced entries, outbox atomicity, and rollback.
4. Run `./gradlew check` and MySQL Testcontainers suite; update this state only with actual results.
5. Review public README, secret scanning, and license choice before public push.

## Initial commit

The initial commit captures the scaffold only. It is not evidence that the payment-posting milestone is complete.
