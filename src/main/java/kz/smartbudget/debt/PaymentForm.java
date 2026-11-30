package kz.smartbudget.debt;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record PaymentForm(
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidOn,
        @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal amountKzt) {
}
