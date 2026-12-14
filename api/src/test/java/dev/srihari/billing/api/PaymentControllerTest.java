package dev.srihari.billing.api;

import dev.srihari.billing.application.PaymentPostingService;
import dev.srihari.billing.domain.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import(PaymentPostingConfiguration.class)
class PaymentControllerTest {
    @Autowired
    MockMvc mvc;

    @MockBean
    PaymentPostingService.PaymentPostingPort port;

    @Test
    void acceptsSyntheticPaymentAndReturnsReceipt() throws Exception {
        UUID paymentId = UUID.fromString("00000000-0000-0000-0000-000000000123");
        when(port.post(any())).thenReturn(new PaymentPostingService.PaymentReceipt(paymentId, "POSTED"));

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", "demo-request-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":"00000000-0000-0000-0000-000000000001",
                                 "invoiceId":"00000000-0000-0000-0000-000000000002",
                                 "amount":125.00,"currency":"USD"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentId").value(paymentId.toString()))
                .andExpect(jsonPath("$.status").value("POSTED"));

        verify(port).post(any(PaymentPostingService.PostPayment.class));
    }

    @Test
    void returnsUnprocessableEntityWhenPaymentCannotBeAppliedToInvoice() throws Exception {
        org.mockito.Mockito.doThrow(new PaymentPostingService.PaymentRejectedException(
                        "Invoice is missing, does not match the payment, or is not open"))
                .when(port).post(any());

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", "demo-request-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":"00000000-0000-0000-0000-000000000001",
                                 "invoiceId":"00000000-0000-0000-0000-000000000002",
                                 "amount":125.00,"currency":"USD"}
                                """))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void returnsConflictWhenIdempotencyKeyIsReusedWithDifferentRequest() throws Exception {
        org.mockito.Mockito.doThrow(new PaymentPostingService.IdempotencyConflictException())
                .when(port).post(any());

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", "demo-request-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":"00000000-0000-0000-0000-000000000001",
                                 "invoiceId":"00000000-0000-0000-0000-000000000002",
                                 "amount":126.00,"currency":"USD"}
                                """))
                .andExpect(status().isConflict());
    }
}
