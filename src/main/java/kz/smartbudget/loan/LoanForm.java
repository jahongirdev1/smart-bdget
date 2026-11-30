package kz.smartbudget.loan;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record LoanForm(
        @NotBlank @Size(max = 100) String lender,
        @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal principalKzt,
        @NotNull @DecimalMin("0") @DecimalMax(value = "100", inclusive = false) @Digits(integer = 2, fraction = 2)
        BigDecimal annualRatePercent,
        @NotNull @Min(1) @Max(360) Integer termMonths,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issuedOn,
        @NotBlank @Size(min = 3, max = 100) String statementKeyword,
        @Size(max = 500) String note) {

    public static LoanForm startingOn(LocalDate today) {
        return new LoanForm("", null, null, 12, today, "", "");
    }

    String noteOrNull() {
        return note == null || note.isBlank() ? null : note.strip();
    }
}
