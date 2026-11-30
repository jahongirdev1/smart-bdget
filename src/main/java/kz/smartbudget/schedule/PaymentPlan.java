package kz.smartbudget.schedule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Dated payments owed in order; money paid covers them earliest first, whatever day it was paid. */
public record PaymentPlan(List<Due> dues) {

    public record Due(int number, LocalDate dueOn, BigDecimal amountKzt) {
    }

    public enum DueState { PAID, PARTLY_PAID, OVERDUE, UPCOMING }

    public record DueOnDate(Due due, DueState state) {
    }

    public enum Standing { PAID, OVERDUE, CURRENT }

    /** {@code nextDueOn} and {@code daysOverdue} refer to the earliest payment not yet fully covered. */
    public record Status(BigDecimal paidKzt, BigDecimal remainingKzt, BigDecimal overdueKzt, LocalDate nextDueOn,
                         long daysOverdue, Standing standing) {
    }

    public PaymentPlan {
        dues = List.copyOf(dues);
    }

    public BigDecimal totalKzt() {
        return coveredUpTo(dues.size());
    }

    public List<DueOnDate> statesOn(LocalDate today, BigDecimal paidKzt) {
        return dues.stream().map(due -> {
            BigDecimal dueUpToHere = coveredUpTo(due.number());
            DueState state;
            if (paidKzt.compareTo(dueUpToHere) >= 0) {
                state = DueState.PAID;
            } else if (due.dueOn().isBefore(today)) {
                state = DueState.OVERDUE;
            } else {
                state = paidKzt.compareTo(dueUpToHere.subtract(due.amountKzt())) > 0
                        ? DueState.PARTLY_PAID : DueState.UPCOMING;
            }
            return new DueOnDate(due, state);
        }).toList();
    }

    /** A payment due today is not overdue yet. */
    public Status statusOn(LocalDate today, BigDecimal paidKzt) {
        BigDecimal dueSoFar = dues.stream().filter(due -> due.dueOn().isBefore(today))
                .map(Due::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = totalKzt().subtract(paidKzt).max(BigDecimal.ZERO);
        BigDecimal overdue = dueSoFar.subtract(paidKzt).max(BigDecimal.ZERO);
        LocalDate nextDueOn = dues.stream()
                .filter(due -> coveredUpTo(due.number()).compareTo(paidKzt) > 0)
                .map(Due::dueOn).findFirst().orElse(null);
        long daysOverdue = overdue.signum() > 0 ? ChronoUnit.DAYS.between(nextDueOn, today) : 0;
        Standing standing = remaining.signum() == 0 ? Standing.PAID
                : overdue.signum() > 0 ? Standing.OVERDUE : Standing.CURRENT;
        return new Status(paidKzt, remaining, overdue, nextDueOn, daysOverdue, standing);
    }

    /** Sum of the first {@code count} payments; {@link Due#number()} starts at 1. */
    private BigDecimal coveredUpTo(int count) {
        return dues.stream().limit(count).map(Due::amountKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
