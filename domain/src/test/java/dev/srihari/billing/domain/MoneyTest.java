package dev.srihari.billing.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyTest {
    @Test
    void preservesExactDecimalValueAndCurrency() {
        assertEquals(Money.of("10.01", "USD"), Money.of("10.010", "USD"));
    }

    @Test
    void rejectsFractionsThatCurrencyCannotRepresent() {
        assertThrows(ArithmeticException.class, () -> Money.of("10.001", "USD"));
    }

    @Test
    void rejectsMixedCurrencyArithmetic() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.of("10.00", "USD").add(Money.of("1.00", "EUR")));
    }
}
