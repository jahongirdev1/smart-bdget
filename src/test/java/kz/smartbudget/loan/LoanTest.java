package kz.smartbudget.loan;

import static kz.smartbudget.analytics.TestTransactions.ACCOUNT;
import static kz.smartbudget.analytics.TestTransactions.income;
import static kz.smartbudget.analytics.TestTransactions.kzt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kz.smartbudget.model.Category;
import org.junit.jupiter.api.Test;

class LoanTest {

    /** 1 000 000 ₸ at 12% a year for 12 months: the textbook annuity of 88 848,79 ₸. */
    private final Loan loan = new Loan(1, "Halyk Bank", new BigDecimal("1000000.00"), new BigDecimal("12.00"), 12,
            LocalDate.of(2026, 1, 15), "Halyk Bank", null);

    @Test
    void monthlyPaymentIsTheAnnuity() {
        assertEquals(new BigDecimal("88848.79"), loan.monthlyPaymentKzt());
    }

    @Test
    void firstMonthPaysInterestOnTheWholePrincipal() {
        Loan.AmortizationRow first = loan.amortization().get(0);

        assertEquals(LocalDate.of(2026, 2, 15), first.payment().dueOn());
        assertEquals(new BigDecimal("10000.00"), first.interestKzt());
        assertEquals(new BigDecimal("78848.79"), first.principalKzt());
        assertEquals(new BigDecimal("921151.21"), first.balanceAfterKzt());
    }

    @Test
    void principalPartsRepayExactlyTheLoan() {
        List<Loan.AmortizationRow> rows = loan.amortization();

        assertEquals(0, rows.get(11).balanceAfterKzt().signum());
        assertEquals(0, new BigDecimal("1000000").compareTo(rows.stream().map(Loan.AmortizationRow::principalKzt)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
    }

    @Test
    void withoutInterestTheLoanIsSplitEvenly() {
        Loan interestFree = new Loan(2, "Kaspi", new BigDecimal("120000"), BigDecimal.ZERO, 12,
                LocalDate.of(2026, 1, 1), "Kaspi", null);

        assertEquals(new BigDecimal("10000.00"), interestFree.monthlyPaymentKzt());
        assertEquals(0, interestFree.totalInterestKzt().signum());
    }

    @Test
    void onlyExpensesNamingTheLenderOnOrAfterIssueRepayIt() {
        assertTrue(loan.isRepaidBy(kzt("a", "2026-02-15", "HALYK BANK: погашение кредита", Category.OTHER, "88848.79")));
        assertFalse(loan.isRepaidBy(kzt("b", "2026-01-10", "Halyk Bank: погашение", Category.OTHER, "88848.79")));
        assertFalse(loan.isRepaidBy(kzt("c", "2026-02-15", "Halyk QR", Category.OTHER, "5000")));
        assertFalse(loan.isRepaidBy(income(ACCOUNT, "d", "2026-02-15", "Halyk Bank", "1000000")));
    }
}
