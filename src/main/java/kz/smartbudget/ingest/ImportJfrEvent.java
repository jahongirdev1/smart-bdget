package kz.smartbudget.ingest;

import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;

@Name("kz.smartbudget.Import")
@Label("Statement import")
@Category("SmartBudget")
public class ImportJfrEvent extends Event {

    @Label("File name")
    String fileName;

    @Label("Rows total")
    int rowsTotal;

    @Label("Rows accepted")
    int rowsAccepted;

    @Label("Rows rejected")
    int rowsRejected;

    @Label("Elapsed milliseconds")
    long elapsedMillis;
}
