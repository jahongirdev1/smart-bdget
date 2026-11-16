package kz.smartbudget.ingest;

import java.util.List;

public interface TransactionParser {

    /** Rows in file order; fields are reference, date, account, amount, currency, merchant. */
    List<RawRow> parseRows(String content);
}
