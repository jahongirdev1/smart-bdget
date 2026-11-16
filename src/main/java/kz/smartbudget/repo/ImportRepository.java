package kz.smartbudget.repo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import kz.smartbudget.ingest.CleaningResult;
import kz.smartbudget.ingest.RejectedRow;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Transaction;
import org.springframework.stereotype.Repository;

@Repository
public class ImportRepository {

    private static final int BATCH_SIZE = 1000;
    private static final String DELETE_SAME_FILE = "DELETE FROM import_batches WHERE file_name = ?";
    private static final String INSERT_BATCH = """
            INSERT INTO import_batches (file_name, imported_at, rows_total, rows_accepted, rows_rejected)
            VALUES (?, ?, ?, ?, ?)""";
    private static final String INSERT_REJECTED =
            "INSERT INTO rejected_rows (batch_id, line_number, raw_line, reason) VALUES (?, ?, ?, ?)";

    private final DataSource dataSource;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public ImportRepository(DataSource dataSource, AccountRepository accountRepository,
                            TransactionRepository transactionRepository) {
        this.dataSource = dataSource;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    /** Replaces any earlier import of the same file name; all-or-nothing in one database transaction. */
    public long saveImport(String fileName, CleaningResult cleaned) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                deleteEarlierImports(connection, fileName);
                long batchId = insertBatch(connection, fileName, cleaned);
                Map<Account, Long> accountIds = findOrCreateAccounts(connection, cleaned);
                transactionRepository.insertAll(connection, batchId, accountIds, cleaned.accepted());
                insertRejected(connection, batchId, cleaned);
                connection.commit();
                return batchId;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot save import of " + fileName, e);
        }
    }

    public void deleteAllImports() {
        try (Connection connection = dataSource.getConnection();
             Statement delete = connection.createStatement()) {
            delete.executeUpdate("DELETE FROM import_batches");
        } catch (SQLException e) {
            throw new PersistenceException("Cannot delete imports", e);
        }
    }

    private static void deleteEarlierImports(Connection connection, String fileName) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(DELETE_SAME_FILE)) {
            delete.setString(1, fileName);
            delete.executeUpdate();
        }
    }

    private static long insertBatch(Connection connection, String fileName, CleaningResult cleaned)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT_BATCH, new String[] {"id"})) {
            insert.setString(1, fileName);
            insert.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            insert.setInt(3, cleaned.totalRows());
            insert.setInt(4, cleaned.accepted().size());
            insert.setInt(5, cleaned.rejected().size());
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private Map<Account, Long> findOrCreateAccounts(Connection connection, CleaningResult cleaned)
            throws SQLException {
        Map<Account, Long> accountIds = new HashMap<>();
        for (Transaction transaction : cleaned.accepted()) {
            if (!accountIds.containsKey(transaction.account())) {
                accountIds.put(transaction.account(),
                        accountRepository.findOrCreateId(connection, transaction.account()));
            }
        }
        return accountIds;
    }

    private static void insertRejected(Connection connection, long batchId, CleaningResult cleaned)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT_REJECTED)) {
            int pending = 0;
            for (RejectedRow row : cleaned.rejected()) {
                insert.setLong(1, batchId);
                insert.setInt(2, row.lineNumber());
                insert.setString(3, row.rawText());
                insert.setString(4, row.reason().name());
                insert.addBatch();
                if (++pending % BATCH_SIZE == 0) {
                    insert.executeBatch();
                }
            }
            insert.executeBatch();
        }
    }
}
