package kz.smartbudget.model;

import java.util.Objects;

public final class Account {

    private final Iban iban;
    private final String ownerLabel;

    public Account(Iban iban, String ownerLabel) {
        this.iban = Objects.requireNonNull(iban, "iban");
        this.ownerLabel = Objects.requireNonNull(ownerLabel, "ownerLabel").strip();
        if (this.ownerLabel.isEmpty()) {
            throw new IllegalArgumentException("Account owner label must not be blank");
        }
    }

    public Iban iban() {
        return iban;
    }

    public String ownerLabel() {
        return ownerLabel;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Account account && iban.equals(account.iban);
    }

    @Override
    public int hashCode() {
        return iban.hashCode();
    }

    @Override
    public String toString() {
        return "Account[" + iban + "]";
    }
}
