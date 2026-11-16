package kz.smartbudget.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ImportProgressLog implements ImportListener {

    private static final Logger LOG = LoggerFactory.getLogger(ImportProgressLog.class);

    @Override
    public void onChunkCleaned(int rowsDone, int rowsTotal) {
        LOG.debug("Cleaned {}/{} rows", rowsDone, rowsTotal);
    }

    @Override
    public void onImportFinished(ImportResult result, long elapsedMillis) {
        LOG.info("Imported {}: {} accepted, {} rejected in {} ms",
                result.fileName(), result.acceptedRows(), result.rejectedRows(), elapsedMillis);
    }
}
