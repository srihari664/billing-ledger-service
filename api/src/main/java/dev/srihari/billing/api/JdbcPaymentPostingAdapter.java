package dev.srihari.billing.api;

import dev.srihari.billing.application.PaymentPostingService;
import dev.srihari.billing.application.PaymentPostingService.PaymentReceipt;
import dev.srihari.billing.application.PaymentPostingService.PostPayment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Repository
public class JdbcPaymentPostingAdapter implements PaymentPostingService.PaymentPostingPort {
    private final JdbcTemplate jdbc;

    public JdbcPaymentPostingAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public PaymentReceipt post(PostPayment command) {
        String requestHash = hash(command);
        UUID paymentId = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO payments (id, account_id, invoice_id, idempotency_key, request_hash,
                                          amount, currency, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, bytes(paymentId), bytes(command.accountId()), bytes(command.invoiceId()),
                    command.idempotencyKey(), requestHash, command.amount().amount(),
                    command.amount().currency().getCurrencyCode(), "POSTED");
        } catch (DuplicateKeyException duplicate) {
            PaymentReceipt existing = findExisting(command, requestHash);
            if (existing != null) {
                return existing;
            }
            throw duplicate;
        }

        int invoiceUpdated = jdbc.update("""
                UPDATE invoices
                SET status = 'PAID'
                WHERE id = ? AND account_id = ? AND amount = ? AND currency = ? AND status = 'OPEN'
                """, bytes(command.invoiceId()), bytes(command.accountId()), command.amount().amount(),
                command.amount().currency().getCurrencyCode());
        if (invoiceUpdated != 1) {
            throw new PaymentPostingService.PaymentRejectedException(
                    "Invoice is missing, does not match the payment, or is not open");
        }

        jdbc.update("""
                INSERT INTO ledger_entries (id, payment_id, account_code, amount, currency)
                VALUES (?, ?, ?, ?, ?), (?, ?, ?, ?, ?)
                """, bytes(UUID.randomUUID()), bytes(paymentId), "CASH", command.amount().amount(),
                command.amount().currency().getCurrencyCode(), bytes(UUID.randomUUID()), bytes(paymentId),
                "RECEIVABLE", command.amount().amount().negate(), command.amount().currency().getCurrencyCode());
        String payload = "{\"paymentId\":\"" + paymentId + "\",\"accountId\":\""
                + command.accountId() + "\",\"invoiceId\":\"" + command.invoiceId()
                + "\",\"amount\":\"" + command.amount().amount().toPlainString()
                + "\",\"currency\":\"" + command.amount().currency().getCurrencyCode() + "\"}";
        jdbc.update("""
                INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload)
                VALUES (?, ?, ?, ?, ?)
                """, bytes(UUID.randomUUID()), "Payment", bytes(paymentId), "PaymentPosted", payload);
        return new PaymentReceipt(paymentId, "POSTED");
    }

    private PaymentReceipt findExisting(PostPayment command, String requestHash) {
        var matches = jdbc.query("""
                SELECT id, request_hash FROM payments WHERE idempotency_key = ?
                """, (rs, row) -> {
            ByteBuffer id = ByteBuffer.wrap(rs.getBytes("id"));
            return new ExistingPayment(new UUID(id.getLong(), id.getLong()), rs.getString("request_hash"));
        }, command.idempotencyKey());
        if (matches.isEmpty()) {
            return null;
        }
        ExistingPayment existing = matches.getFirst();
        if (!requestHash.equals(existing.requestHash())) {
            throw new PaymentPostingService.IdempotencyConflictException();
        }
        return new PaymentReceipt(existing.id(), "POSTED");
    }

    private static String hash(PostPayment command) {
        String canonical = command.accountId() + "\n" + command.invoiceId() + "\n"
                + command.amount().amount().toPlainString() + "\n"
                + command.amount().currency().getCurrencyCode();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static byte[] bytes(UUID id) {
        return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits())
                .putLong(id.getLeastSignificantBits()).array();
    }

    private record ExistingPayment(UUID id, String requestHash) {
    }
}
