package kz.smartbudget.debt;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record DebtForm(
        @NotNull Long clientId,
        @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal totalKzt,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issuedOn,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate firstDueOn,
        @NotNull @Min(1) @Max(120) Integer installments,
        @Size(max = 500) String note) {

    public static DebtForm startingOn(LocalDate today, Long clientId) {
        return new DebtForm(clientId, null, today, today.plusMonths(1), 1, "");
    }

    @AssertTrue
    public boolean isFirstDueNotBeforeIssue() {
        return issuedOn == null || firstDueOn == null || !firstDueOn.isBefore(issuedOn);
    }

    String noteOrNull() {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
