package kz.smartbudget.loan;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import kz.smartbudget.model.MerchantNames;
import kz.smartbudget.model.Transaction;
import kz.smartbudget.schedule.PaymentPlan;

/**
 * A bank loan repaid in equal monthly (annuity) payments, the first one month after {@code issuedOn}.
 * Its repayments are the statement expenses whose merchant contains {@code statementKeyword}.
 */
public record Loan(long id, String lender, BigDecimal principalKzt, BigDecimal annualRatePercent, int termMonths,
                   LocalDate issuedOn, String statementKeyword, String note) {

    public record AmortizationRow(PaymentPlan.Due payment, BigDecimal interestKzt, BigDecimal principalKzt,
                                  BigDecimal balanceAfterKzt) {
    }

    private static final BigDecimal MONTHS_TIMES_PERCENT = BigDecimal.valueOf(1200);

    public BigDecimal monthlyRate() {
        return annualRatePercent.divide(MONTHS_TIMES_PERCENT, MathContext.DECIMAL64);
    }

    /** P·r·(1+r)ⁿ / ((1+r)ⁿ − 1), or P / n without interest; rounded to the tiyn. */
    public BigDecimal monthlyPaymentKzt() {
        BigDecimal rate = monthlyRate();
        if (rate.signum() == 0) {
            return principalKzt.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP);
        }
        BigDecimal growth = BigDecimal.ONE.add(rate).pow(termMonths, MathContext.DECIMAL64);
        return principalKzt.multiply(rate).multiply(growth)
                .divide(growth.subtract(BigDecimal.ONE), 2, RoundingMode.HALF_UP);
    }

    /** Interest is the month's rate on the balance; the last payment clears whatever balance rounding left. */
    public List<AmortizationRow> amortization() {
        BigDecimal payment = monthlyPaymentKzt();
        List<AmortizationRow> rows = new ArrayList<>();
        BigDecimal balance = principalKzt;
        for (int number = 1; number <= termMonths; number++) {
            BigDecimal interest = balance.multiply(monthlyRate()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principal = number == termMonths ? balance : payment.subtract(interest).min(balance);
            balance = balance.subtract(principal);
            rows.add(new AmortizationRow(new PaymentPlan.Due(number, issuedOn.plusMonths(number),
                    principal.add(interest)), interest, principal, balance));
        }
        return rows;
    }

    public PaymentPlan plan() {
        return new PaymentPlan(amortization().stream().map(AmortizationRow::payment).toList());
    }

    public BigDecimal totalInterestKzt() {
        return amortization().stream().map(AmortizationRow::interestKzt).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean isRepaidBy(Transaction transaction) {
        return transaction.isExpense() && !transaction.bookedOn().isBefore(issuedOn)
                && MerchantNames.keyOf(transaction.merchant()).contains(MerchantNames.keyOf(statementKeyword));
    }
}
