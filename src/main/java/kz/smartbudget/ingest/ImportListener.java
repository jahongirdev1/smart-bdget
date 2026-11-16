package kz.smartbudget.ingest;

public interface ImportListener {

    default void onChunkCleaned(int rowsDone, int rowsTotal) {
    }

    default void onImportFinished(ImportResult result, long elapsedMillis) {
    }
}
