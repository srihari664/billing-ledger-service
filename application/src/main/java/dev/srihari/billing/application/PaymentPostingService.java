package dev.srihari.billing.application;

import dev.srihari.billing.domain.Money;

import java.util.Objects;
import java.util.UUID;

/** Coordinates an idempotent payment command through the posting persistence port. */
public final class PaymentPostingService {
    private final PaymentPostingPort port;

    public PaymentPostingService(PaymentPostingPort port) {
        this.port = Objects.requireNonNull(port, "port");
    }

    public PaymentReceipt post(PostPayment command) {
        Objects.requireNonNull(command, "command");
        command.amount().requirePositive();
        return port.post(command);
    }

    public record PostPayment(UUID accountId, UUID invoiceId, Money amount, String idempotencyKey) {
        public PostPayment {
            Objects.requireNonNull(accountId, "accountId");
            Objects.requireNonNull(invoiceId, "invoiceId");
            Objects.requireNonNull(amount, "amount");
            if (idempotencyKey == null || idempotencyKey.isBlank()) {
                throw new IllegalArgumentException("idempotencyKey must not be blank");
            }
        }
    }

    public record PaymentReceipt(UUID paymentId, String status) {
        public PaymentReceipt {
            Objects.requireNonNull(paymentId, "paymentId");
            Objects.requireNonNull(status, "status");
        }
    }

    public static final class PaymentRejectedException extends RuntimeException {
        public PaymentRejectedException(String message) {
            super(message);
        }
    }

    /** A persistence implementation must hash the canonical command and atomically persist all effects. */
    public static final class IdempotencyConflictException extends RuntimeException {
        public IdempotencyConflictException() {
            super("Idempotency key was already used for a different payment request");
        }
    }

    public interface PaymentPostingPort {
        PaymentReceipt post(PostPayment command);
    }
}
