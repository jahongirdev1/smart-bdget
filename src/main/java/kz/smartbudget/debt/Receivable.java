package kz.smartbudget.debt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.stream.IntStream;
import kz.smartbudget.schedule.PaymentPlan;

/** Owed by a client in {@code installments} equal monthly parts from {@code firstDueOn}; one part is a plain debt. */
public record Receivable(long id, long clientId, String clientName, BigDecimal totalKzt, LocalDate issuedOn,
                         LocalDate firstDueOn, int installments, String note) {

    public boolean isInstallmentPlan() {
        return installments > 1;
    }

    /** Equal parts rounded down to the tiyn; the last part takes the remainder so the parts sum to the total. */
    public PaymentPlan plan() {
        BigDecimal part = totalKzt.divide(BigDecimal.valueOf(installments), 2, RoundingMode.DOWN);
        BigDecimal last = totalKzt.subtract(part.multiply(BigDecimal.valueOf(installments - 1L)));
        return new PaymentPlan(IntStream.range(0, installments)
                .mapToObj(index -> new PaymentPlan.Due(index + 1, firstDueOn.plusMonths(index),
                        index == installments - 1 ? last : part))
                .toList());
    }
}
