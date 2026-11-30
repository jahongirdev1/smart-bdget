package kz.smartbudget.client;

import java.time.LocalDate;

/** {@code phone}, {@code iinBin} and {@code note} are null when not given. */
public record Client(long id, String name, String phone, String iinBin, String note, LocalDate createdOn) {
}
