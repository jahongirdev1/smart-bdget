package kz.smartbudget.debt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;

/** Owed by a client in {@code installments} equal monthly parts from {@code firstDueOn}; one part is a plain debt. */
public record Receivable(long id, long clientId, String clientName, BigDecimal totalKzt, LocalDate issuedOn,
                         LocalDate firstDueOn, int installments, String note) {

    public record Installment(int number, LocalDate dueOn, BigDecimal amountKzt) {
    }

    public enum InstallmentState { PAID, PARTLY_PAID, OVERDUE, UPCOMING }

    public record ScheduledInstallment(Installment installment, InstallmentState state) {
    }

    public enum Standing { PAID, OVERDUE, CURRENT }

    /** {@code nextDueOn} and {@code daysOverdue} refer to the earliest part not yet fully paid. */
    public record Status(BigDecimal paidKzt, BigDecimal remainingKzt, BigDecimal overdueKzt, LocalDate nextDueOn,
                         long daysOverdue, Standing standing) {
    }

    public boolean isInstallmentPlan() {
        return installments > 1;
    }

    /** Equal parts rounded down to the tiyn; the last part takes the remainder so the parts sum to the total. */
    public List<Installment> schedule() {
        BigDecimal part = totalKzt.divide(BigDecimal.valueOf(installments), 2, RoundingMode.DOWN);
        BigDecimal last = totalKzt.subtract(part.multiply(BigDecimal.valueOf(installments - 1L)));
        return IntStream.range(0, installments)
                .mapToObj(index -> new Installment(index + 1, firstDueOn.plusMonths(index),
                        index == installments - 1 ? last : part))
                .toList();
    }

    /** Payments cover parts in due order, whatever day they were made. */
    public List<ScheduledInstallment> scheduleOn(LocalDate today, BigDecimal paidKzt) {
        List<Installment> parts = schedule();
        return parts.stream().map(part -> {
            BigDecimal dueUpToHere = cumulativeTotal(parts, part.number());
            BigDecimal dueBefore = dueUpToHere.subtract(part.amountKzt());
            InstallmentState state;
            if (paidKzt.compareTo(dueUpToHere) >= 0) {
                state = InstallmentState.PAID;
            } else if (part.dueOn().isBefore(today)) {
                state = InstallmentState.OVERDUE;
            } else {
                state = paidKzt.compareTo(dueBefore) > 0 ? InstallmentState.PARTLY_PAID : InstallmentState.UPCOMING;
            }
            return new ScheduledInstallment(part, state);
        }).toList();
    }

    /** A part due today is not overdue yet. */
    public Status statusOn(LocalDate today, BigDecimal paidKzt) {
        List<Installment> parts = schedule();
        BigDecimal dueSoFar = parts.stream().filter(part -> part.dueOn().isBefore(today))
                .map(Installment::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = totalKzt.subtract(paidKzt).max(BigDecimal.ZERO);
        BigDecimal overdue = dueSoFar.subtract(paidKzt).max(BigDecimal.ZERO);
        LocalDate nextDueOn = parts.stream()
                .filter(part -> cumulativeTotal(parts, part.number()).compareTo(paidKzt) > 0)
                .map(Installment::dueOn).findFirst().orElse(null);
        long daysOverdue = overdue.signum() > 0 ? ChronoUnit.DAYS.between(nextDueOn, today) : 0;
        Standing standing = remaining.signum() == 0 ? Standing.PAID
                : overdue.signum() > 0 ? Standing.OVERDUE : Standing.CURRENT;
        return new Status(paidKzt, remaining, overdue, nextDueOn, daysOverdue, standing);
    }

    private static BigDecimal cumulativeTotal(List<Installment> parts, int upToNumber) {
        return parts.stream().limit(upToNumber).map(Installment::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
