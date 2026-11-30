package kz.smartbudget.loan;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import kz.smartbudget.repo.PersistenceException;
import org.springframework.stereotype.Repository;

@Repository
public class LoanRepository {

    private static final String COLUMNS =
            "id, lender, principal_kzt, annual_rate_percent, term_months, issued_on, statement_keyword, note";
    private static final String INSERT = """
            INSERT INTO loans (lender, principal_kzt, annual_rate_percent, term_months, issued_on, statement_keyword, note)
            VALUES (?, ?, ?, ?, ?, ?, ?)""";

    private final DataSource dataSource;

    public LoanRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Newest first. */
    public List<Loan> findLoans() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT " + COLUMNS + " FROM loans ORDER BY issued_on DESC, id DESC");
             ResultSet rows = select.executeQuery()) {
            List<Loan> loans = new ArrayList<>();
            while (rows.next()) {
                loans.add(readLoan(rows));
            }
            return loans;
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read loans", e);
        }
    }

    public Optional<Loan> findLoan(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement("SELECT " + COLUMNS + " FROM loans WHERE id = ?")) {
            select.setLong(1, id);
            try (ResultSet row = select.executeQuery()) {
                return row.next() ? Optional.of(readLoan(row)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read loan " + id, e);
        }
    }

    /** All or none, in one database transaction. */
    public void insertLoans(List<LoanForm> forms) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                for (LoanForm form : forms) {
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
            throw new PersistenceException("Cannot import loans", e);
        }
    }

    public long insertLoan(LoanForm form) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(INSERT, new String[] {"id"})) {
            bindForm(insert, form);
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot add a loan", e);
        }
    }

    public void deleteLoan(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement delete = connection.prepareStatement("DELETE FROM loans WHERE id = ?")) {
            delete.setLong(1, id);
            delete.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Cannot delete loan " + id, e);
        }
    }

    private static void bindForm(PreparedStatement insert, LoanForm form) throws SQLException {
        insert.setString(1, form.lender().strip());
        insert.setBigDecimal(2, form.principalKzt());
        insert.setBigDecimal(3, form.annualRatePercent());
        insert.setInt(4, form.termMonths());
        insert.setDate(5, Date.valueOf(form.issuedOn()));
        insert.setString(6, form.statementKeyword().strip());
        insert.setString(7, form.noteOrNull());
    }

    private static Loan readLoan(ResultSet row) throws SQLException {
        return new Loan(row.getLong("id"), row.getString("lender"), row.getBigDecimal("principal_kzt"),
                row.getBigDecimal("annual_rate_percent"), row.getInt("term_months"),
                row.getDate("issued_on").toLocalDate(), row.getString("statement_keyword"), row.getString("note"));
    }
}
