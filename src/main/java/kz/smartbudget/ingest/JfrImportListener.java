package kz.smartbudget.ingest;

import org.springframework.stereotype.Component;

@Component
public class JfrImportListener implements ImportListener {

    @Override
    public void onImportFinished(ImportResult result, long elapsedMillis) {
        ImportJfrEvent event = new ImportJfrEvent();
        if (!event.isEnabled()) {
            return;
        }
        event.fileName = result.fileName();
        event.rowsTotal = result.totalRows();
        event.rowsAccepted = result.acceptedRows();
        event.rowsRejected = result.rejectedRows();
        event.elapsedMillis = elapsedMillis;
        event.commit();
    }
}
