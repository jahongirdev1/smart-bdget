package kz.smartbudget.debt;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kz.smartbudget.debt.Receivable.InstallmentState;
import kz.smartbudget.debt.Receivable.Standing;
import org.junit.jupiter.api.Test;

class ReceivableTest {

    /** 100 000 ₸ in three monthly parts from 10 January 2026. */
    private final Receivable plan = new Receivable(1, 1, "Айгерим", new BigDecimal("100000.00"),
            LocalDate.of(2025, 12, 20), LocalDate.of(2026, 1, 10), 3, null);

    private static BigDecimal kzt(String amount) {
        return new BigDecimal(amount);
    }

    @Test
    void partsAreEqualAndTheLastTakesTheRoundingRemainder() {
        assertEquals(List.of(kzt("33333.33"), kzt("33333.33"), kzt("33333.34")),
                plan.schedule().stream().map(Receivable.Installment::amountKzt).toList());
        assertEquals(List.of(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 2, 10), LocalDate.of(2026, 3, 10)),
                plan.schedule().stream().map(Receivable.Installment::dueOn).toList());
    }

    @Test
    void aPartDueTodayIsNotOverdueYet() {
        Receivable.Status status = plan.statusOn(LocalDate.of(2026, 1, 10), BigDecimal.ZERO);

        assertEquals(Standing.CURRENT, status.standing());
        assertEquals(LocalDate.of(2026, 1, 10), status.nextDueOn());
    }

    @Test
    void anUnpaidPartIsOverdueFromTheNextDayAndCountsDaysFromItsDueDate() {
        Receivable.Status status = plan.statusOn(LocalDate.of(2026, 2, 15), kzt("10000"));

        assertEquals(Standing.OVERDUE, status.standing());
        assertEquals(kzt("56666.66"), status.overdueKzt());
        assertEquals(kzt("90000.00"), status.remainingKzt());
        assertEquals(36, status.daysOverdue());
    }

    @Test
    void anEarlyPaymentCoversPartsInDueOrder() {
        List<InstallmentState> states = plan.scheduleOn(LocalDate.of(2026, 1, 5), kzt("40000")).stream()
                .map(Receivable.ScheduledInstallment::state).toList();

        assertEquals(List.of(InstallmentState.PAID, InstallmentState.PARTLY_PAID, InstallmentState.UPCOMING), states);
        assertEquals(LocalDate.of(2026, 2, 10), plan.statusOn(LocalDate.of(2026, 1, 5), kzt("40000")).nextDueOn());
    }

    @Test
    void aFullyPaidDebtHasNoNextDueDate() {
        Receivable.Status status = plan.statusOn(LocalDate.of(2026, 6, 1), kzt("100000"));

        assertEquals(Standing.PAID, status.standing());
        assertEquals(null, status.nextDueOn());
        assertEquals(0, status.daysOverdue());
    }
}
