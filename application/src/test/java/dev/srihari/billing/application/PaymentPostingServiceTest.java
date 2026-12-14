package dev.srihari.billing.application;

import dev.srihari.billing.domain.Money;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentPostingServiceTest {
    @Test
    void rejectsZeroPaymentBeforeCallingPersistence() {
        AtomicInteger calls = new AtomicInteger();
        PaymentPostingService service = new PaymentPostingService(command -> {
            calls.incrementAndGet();
            return new PaymentPostingService.PaymentReceipt(UUID.randomUUID(), "POSTED");
        });

        assertThrows(IllegalArgumentException.class, () -> service.post(command(Money.of("0.00", "USD"))));
        assertEquals(0, calls.get());
    }

    @Test
    void propagatesInvoiceRejectionWithoutReportingPaymentAsPosted() {
        PaymentPostingService service = new PaymentPostingService(command -> {
            throw new PaymentPostingService.PaymentRejectedException("invoice is not payable");
        });

        assertThrows(PaymentPostingService.PaymentRejectedException.class,
                () -> service.post(command(Money.of("125.00", "USD"))));
    }

    @Test
    void acceptsPositivePaymentAndReturnsReceipt() {
        UUID paymentId = UUID.randomUUID();
        PaymentPostingService service = new PaymentPostingService(command ->
                new PaymentPostingService.PaymentReceipt(paymentId, "POSTED"));

        assertEquals(paymentId, service.post(command(Money.of("125.00", "USD"))).paymentId());
    }

    private static PaymentPostingService.PostPayment command(Money amount) {
        return new PaymentPostingService.PostPayment(UUID.randomUUID(), UUID.randomUUID(), amount, "demo-request-001");
    }
}
