package kz.smartbudget.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

public record Transaction(
        String reference,
        Account account,
        LocalDate bookedOn,
        Flow flow,
        Money original,
        BigDecimal amountKzt,
        String merchant,
        Category category) {

    public Transaction {
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(bookedOn, "bookedOn");
        Objects.requireNonNull(flow, "flow");
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(amountKzt, "amountKzt");
        Objects.requireNonNull(merchant, "merchant");
        Objects.requireNonNull(category, "category");
        if (amountKzt.signum() < 0) {
            throw new IllegalArgumentException("amountKzt must not be negative");
        }
        merchant = merchant.strip();
        if (merchant.isEmpty()) {
            throw new IllegalArgumentException("merchant must not be blank");
        }
        amountKzt = amountKzt.setScale(2, RoundingMode.HALF_UP);
    }

    public Transaction withCategory(Category newCategory) {
        return new Transaction(reference, account, bookedOn, flow, original, amountKzt, merchant, newCategory);
    }

    public boolean isExpense() {
        return flow == Flow.EXPENSE;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String reference;
        private Account account;
        private LocalDate bookedOn;
        private Flow flow = Flow.EXPENSE;
        private Money original;
        private BigDecimal amountKzt;
        private String merchant;
        private Category category = Category.UNCATEGORIZED;

        private Builder() {
        }

        public Builder reference(String value) {
            this.reference = value;
            return this;
        }

        public Builder account(Account value) {
            this.account = value;
            return this;
        }

        public Builder bookedOn(LocalDate value) {
            this.bookedOn = value;
            return this;
        }

        public Builder flow(Flow value) {
            this.flow = value;
            return this;
        }

        public Builder original(Money value) {
            this.original = value;
            return this;
        }

        public Builder amountKzt(BigDecimal value) {
            this.amountKzt = value;
            return this;
        }

        public Builder merchant(String value) {
            this.merchant = value;
            return this;
        }

        public Builder category(Category value) {
            this.category = value;
            return this;
        }

        public Transaction build() {
            return new Transaction(reference, account, bookedOn, flow, original, amountKzt, merchant, category);
        }
    }
}
