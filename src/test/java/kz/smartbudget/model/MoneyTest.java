package kz.smartbudget.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    private static final Currency TENGE = Currency.getInstance("KZT");

    @Test
    void roundsToTwoDecimals() {
        assertEquals(new BigDecimal("12.35"), new Money(new BigDecimal("12.345"), TENGE).amount());
    }

    @Test
    void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class, () -> new Money(new BigDecimal("-1"), TENGE));
    }
}
