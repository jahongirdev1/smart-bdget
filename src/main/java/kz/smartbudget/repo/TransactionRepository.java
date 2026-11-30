package kz.smartbudget.repo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import kz.smartbudget.model.Account;
import kz.smartbudget.model.Category;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Iban;
import kz.smartbudget.model.Money;
import kz.smartbudget.model.Transaction;
import org.springframework.stereotype.Repository;

@Repository
public class TransactionRepository {

    private static final int BATCH_SIZE = 1000;
    private static final String INSERT = """
            INSERT INTO transactions
                (batch_id, reference, account_id, booked_on, flow, amount, currency, amount_kzt, merchant, category)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""";
    private static final String SELECT_ALL = """
            SELECT t.reference, t.booked_on, t.flow, t.amount, t.currency, t.amount_kzt, t.merchant, t.category,
                   a.iban, a.owner_label
            FROM transactions t JOIN accounts a ON a.id = t.account_id
            ORDER BY t.booked_on, t.id""";

    private final DataSource dataSource;

    public TransactionRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    void insertAll(Connection connection, long batchId, Map<Account, Long> accountIds,
                   List<Transaction> transactions) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
            int pending = 0;
            for (Transaction transaction : transactions) {
                bind(insert, batchId, accountIds.get(transaction.account()), transaction);
                insert.addBatch();
                if (++pending % BATCH_SIZE == 0) {
                    insert.executeBatch();
                }
            }
            insert.executeBatch();
        }
    }

    public List<Transaction> findAll() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT_ALL);
             ResultSet rows = select.executeQuery()) {
            List<Transaction> transactions = new ArrayList<>();
            while (rows.next()) {
                transactions.add(readTransaction(rows));
            }
            return transactions;
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read transactions", e);
        }
    }

    private static void bind(PreparedStatement insert, long batchId, long accountId, Transaction transaction)
            throws SQLException {
        insert.setLong(1, batchId);
        insert.setString(2, transaction.reference());
        insert.setLong(3, accountId);
        insert.setObject(4, transaction.bookedOn(), Types.DATE);
        insert.setString(5, transaction.flow().name());
        insert.setBigDecimal(6, transaction.original().amount());
        insert.setString(7, transaction.original().currency().getCurrencyCode());
        insert.setBigDecimal(8, transaction.amountKzt());
        insert.setString(9, transaction.merchant());
        insert.setString(10, transaction.category().name());
    }

    private static Transaction readTransaction(ResultSet row) throws SQLException {
        Account account = new Account(new Iban(row.getString("iban")), row.getString("owner_label"));
        Money original = new Money(row.getBigDecimal("amount"), Currency.getInstance(row.getString("currency")));
        return Transaction.builder()
                .reference(row.getString("reference"))
                .account(account)
                .bookedOn(row.getObject("booked_on", java.time.LocalDate.class))
                .flow(Flow.valueOf(row.getString("flow")))
                .original(original)
                .amountKzt(row.getBigDecimal("amount_kzt"))
                .merchant(row.getString("merchant"))
                .category(Category.valueOf(row.getString("category")))
                .build();
    }
}
