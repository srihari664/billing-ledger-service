package dev.srihari.billing.api;

import dev.srihari.billing.application.PaymentPostingService;
import dev.srihari.billing.application.PaymentPostingService.PaymentReceipt;
import dev.srihari.billing.application.PaymentPostingService.PostPayment;
import dev.srihari.billing.domain.Money;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentPostingService service;

    public PaymentController(PaymentPostingService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PaymentReceipt> postPayment(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {
        var command = new PostPayment(request.accountId(), request.invoiceId(),
                new Money(request.amount(), Currency.getInstance(request.currency())), idempotencyKey);
        var receipt = service.post(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(receipt);
    }

    public record PaymentRequest(@NotNull UUID accountId, @NotNull UUID invoiceId,
                                 @NotNull @Positive BigDecimal amount,
                                 @NotNull @Pattern(regexp = "^[A-Z]{3}$") String currency) {
    }
}
