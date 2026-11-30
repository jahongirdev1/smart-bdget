package kz.smartbudget.debt;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import kz.smartbudget.repo.PersistenceException;
import org.springframework.stereotype.Repository;

@Repository
public class DebtRepository {

    public record ReceivableWithPaid(Receivable receivable, BigDecimal paidKzt) {
    }

    public record Payment(long id, LocalDate paidOn, BigDecimal amountKzt) {
    }

    private static final String RECEIVABLE_COLUMNS = """
            r.id, r.client_id, c.name AS client_name, r.total_kzt, r.issued_on, r.first_due_on, r.installments, r.note""";
    private static final String SELECT_WITH_PAID = "SELECT " + RECEIVABLE_COLUMNS + """
            , COALESCE((SELECT SUM(p.amount_kzt) FROM receivable_payments p WHERE p.receivable_id = r.id), 0) AS paid_kzt
            FROM receivables r JOIN clients c ON c.id = r.client_id""";
    private static final String INSERT_RECEIVABLE = """
            INSERT INTO receivables (client_id, total_kzt, issued_on, first_due_on, installments, note)
            VALUES (?, ?, ?, ?, ?, ?)""";
    private static final String SELECT_PAYMENTS =
            "SELECT id, paid_on, amount_kzt FROM receivable_payments WHERE receivable_id = ? ORDER BY paid_on, id";
    private static final String INSERT_PAYMENT =
            "INSERT INTO receivable_payments (receivable_id, paid_on, amount_kzt) VALUES (?, ?, ?)";

    private final DataSource dataSource;

    public DebtRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Newest first. */
    public List<ReceivableWithPaid> findReceivables() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     SELECT_WITH_PAID + " ORDER BY r.issued_on DESC, r.id DESC");
             ResultSet rows = select.executeQuery()) {
            List<ReceivableWithPaid> receivables = new ArrayList<>();
            while (rows.next()) {
                receivables.add(new ReceivableWithPaid(readReceivable(rows), rows.getBigDecimal("paid_kzt")));
            }
            return receivables;
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read debts", e);
        }
    }

    public Optional<ReceivableWithPaid> findReceivable(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT_WITH_PAID + " WHERE r.id = ?")) {
            select.setLong(1, id);
            try (ResultSet row = select.executeQuery()) {
                return row.next()
                        ? Optional.of(new ReceivableWithPaid(readReceivable(row), row.getBigDecimal("paid_kzt")))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read debt " + id, e);
        }
    }

    /** All or none, in one database transaction. */
    public void insertReceivables(List<DebtForm> forms) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insert = connection.prepareStatement(INSERT_RECEIVABLE)) {
                for (DebtForm form : forms) {
                    bindForm(insert, form);
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot import debts", e);
        }
    }

    public long insertReceivable(DebtForm form) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(INSERT_RECEIVABLE, new String[] {"id"})) {
            bindForm(insert, form);
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot add a debt", e);
        }
    }

    public void deleteReceivable(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement delete = connection.prepareStatement("DELETE FROM receivables WHERE id = ?")) {
            delete.setLong(1, id);
            delete.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Cannot delete debt " + id, e);
        }
    }

    public List<Payment> findPayments(long receivableId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT_PAYMENTS)) {
            select.setLong(1, receivableId);
            try (ResultSet rows = select.executeQuery()) {
                List<Payment> payments = new ArrayList<>();
                while (rows.next()) {
                    payments.add(new Payment(rows.getLong("id"), rows.getDate("paid_on").toLocalDate(),
                            rows.getBigDecimal("amount_kzt")));
                }
                return payments;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read payments of debt " + receivableId, e);
        }
    }

    public void insertPayment(long receivableId, PaymentForm form) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(INSERT_PAYMENT)) {
            insert.setLong(1, receivableId);
            insert.setDate(2, Date.valueOf(form.paidOn()));
            insert.setBigDecimal(3, form.amountKzt());
            insert.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Cannot add a payment to debt " + receivableId, e);
        }
    }

    private static void bindForm(PreparedStatement insert, DebtForm form) throws SQLException {
        insert.setLong(1, form.clientId());
        insert.setBigDecimal(2, form.totalKzt());
        insert.setDate(3, Date.valueOf(form.issuedOn()));
        insert.setDate(4, Date.valueOf(form.firstDueOn()));
        insert.setInt(5, form.installments());
        insert.setString(6, form.noteOrNull());
    }

    private static Receivable readReceivable(ResultSet row) throws SQLException {
        return new Receivable(row.getLong("id"), row.getLong("client_id"), row.getString("client_name"),
                row.getBigDecimal("total_kzt"), row.getDate("issued_on").toLocalDate(),
                row.getDate("first_due_on").toLocalDate(), row.getInt("installments"), row.getString("note"));
    }
}
