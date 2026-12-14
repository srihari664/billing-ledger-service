package dev.srihari.billing.api;

import dev.srihari.billing.application.PaymentPostingService;
import dev.srihari.billing.application.PaymentPostingService.PostPayment;
import dev.srihari.billing.domain.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.ByteBuffer;
import java.util.Currency;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers
@SpringBootTest
class JdbcPaymentPostingAdapterTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("billing_ledger")
            .withUsername("billing")
            .withPassword("billing");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    PaymentPostingService.PaymentPostingPort port;

    @Autowired
    JdbcTemplate jdbc;

    private UUID accountId;
    private UUID invoiceId;

    @BeforeEach
    void seedAccountAndInvoice() {
        jdbc.update("DELETE FROM outbox_events");
        jdbc.update("DELETE FROM ledger_entries");
        jdbc.update("DELETE FROM payments");
        jdbc.update("DELETE FROM invoices");
        jdbc.update("DELETE FROM accounts");
        accountId = UUID.randomUUID();
        invoiceId = UUID.randomUUID();
        jdbc.update("INSERT INTO accounts (id, account_number, currency) VALUES (?, ?, ?)",
                bytes(accountId), "acct-" + accountId, "USD");
        jdbc.update("INSERT INTO invoices (id, account_id, invoice_number, amount, currency, status) VALUES (?, ?, ?, ?, ?, ?)",
                bytes(invoiceId), bytes(accountId), "inv-" + invoiceId, "125.00", "USD", "OPEN");
    }

    @Test
    void persistsPaymentAndReplaysTheOriginalReceiptForIdenticalRequest() {
        PostPayment command = command("request-1", "125.00");

        var first = port.post(command);
        var replay = port.post(command);

        assertEquals(first, replay);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT SUM(amount) FROM ledger_entries", java.math.BigDecimal.class)
                .compareTo(new java.math.BigDecimal("0.0000")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries WHERE amount = ?", Integer.class,
                new java.math.BigDecimal("125.0000")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries WHERE amount = ?", Integer.class,
                new java.math.BigDecimal("-125.0000")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries WHERE payment_id = ?", Integer.class,
                bytes(first.paymentId())));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE aggregate_id = ?", Integer.class,
                bytes(first.paymentId())));
        assertEquals("PAID", jdbc.queryForObject("SELECT status FROM invoices WHERE id = ?", String.class,
                bytes(invoiceId)));
    }

    @Test
    void rejectsPaymentWhenInvoiceAmountDoesNotMatchAndWritesNothing() {
        assertThrows(PaymentPostingService.PaymentRejectedException.class,
                () -> port.post(command("invoice-amount-mismatch", "124.00")));

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class));
        assertEquals("OPEN", jdbc.queryForObject("SELECT status FROM invoices WHERE id = ?", String.class,
                bytes(invoiceId)));
    }

    @Test
    void rejectsSecondPaymentForAnAlreadyPaidInvoice() {
        port.post(command("first-invoice-payment", "125.00"));

        assertThrows(PaymentPostingService.PaymentRejectedException.class,
                () -> port.post(command("second-invoice-payment", "125.00")));

        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class));
    }

    @Test
    void rejectsInvoiceOwnedByDifferentAccountAndWritesNothing() {
        UUID otherAccountId = UUID.randomUUID();
        jdbc.update("INSERT INTO accounts (id, account_number, currency) VALUES (?, ?, ?)",
                bytes(otherAccountId), "acct-" + otherAccountId, "USD");

        assertThrows(PaymentPostingService.PaymentRejectedException.class,
                () -> port.post(new PostPayment(otherAccountId, invoiceId,
                        Money.of("125.00", "USD"), "wrong-account")));

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class));
        assertEquals("OPEN", jdbc.queryForObject("SELECT status FROM invoices WHERE id = ?", String.class,
                bytes(invoiceId)));
    }

    @Test
    void rejectsReuseOfIdempotencyKeyWithDifferentRequest() {
        port.post(command("request-2", "125.00"));

        assertThrows(PaymentPostingService.IdempotencyConflictException.class,
                () -> port.post(command("request-2", "126.00")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
    }

    @Test
    void concurrentIdenticalRequestsCreateOnePaymentAndReturnOneReceipt() throws Exception {
        PostPayment command = command("request-race", "125.00");
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return port.post(command);
            });
            var second = executor.submit(() -> {
                start.await();
                return port.post(command);
            });
            start.countDown();

            var firstReceipt = first.get(10, TimeUnit.SECONDS);
            var secondReceipt = second.get(10, TimeUnit.SECONDS);
            assertEquals(firstReceipt, secondReceipt);
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class));
            assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries", Integer.class));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class));
        }
    }

    private PostPayment command(String key, String amount) {
        return new PostPayment(accountId, invoiceId,
                Money.of(amount, Currency.getInstance("USD").getCurrencyCode()), key);
    }

    private static byte[] bytes(UUID id) {
        return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
    }
}
