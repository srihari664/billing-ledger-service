# Contributing

Use synthetic fixtures only. Do not submit real financial/customer data, credentials, or employer-owned code.

Before proposing a change, explain the failure mode or user-visible behavior it addresses. Add tests for financial invariants and update `docs/ai/CURRENT_STATE.md` only with checks actually run.

The payment-posting guarantees are not complete in the initial scaffold. Contributions must not claim idempotent persistence, atomic outbox writes, or MySQL integration coverage until implemented and verified.

Run `./gradlew check` after the Gradle wrapper is available. Database integration tests require Docker and a running Testcontainers-compatible environment.
