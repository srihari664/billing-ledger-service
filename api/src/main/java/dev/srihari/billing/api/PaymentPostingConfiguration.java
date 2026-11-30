package dev.srihari.billing.api;

import dev.srihari.billing.application.PaymentPostingService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentPostingConfiguration {
    @Bean
    PaymentPostingService paymentPostingService(PaymentPostingService.PaymentPostingPort port) {
        return new PaymentPostingService(port);
    }
}
