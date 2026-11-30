package kz.smartbudget.client;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.sql.DataSource;
import kz.smartbudget.repo.PersistenceException;
import org.springframework.stereotype.Repository;

@Repository
public class ClientRepository {

    private static final String COLUMNS = "id, name, phone, iin_bin, note, created_on";
    private static final String SEARCH = "SELECT " + COLUMNS + """
             FROM clients
            WHERE ? = '' OR LOWER(name) LIKE ? OR phone LIKE ? OR iin_bin LIKE ?
            ORDER BY LOWER(name), id""";
    private static final String SELECT_ONE = "SELECT " + COLUMNS + " FROM clients WHERE id = ?";
    private static final String INSERT =
            "INSERT INTO clients (name, phone, iin_bin, note, created_on) VALUES (?, ?, ?, ?, ?)";
    private static final String DELETE_WITHOUT_DEBTS =
            "DELETE FROM clients WHERE id = ? AND NOT EXISTS (SELECT 1 FROM receivables WHERE client_id = ?)";
    private static final String UPDATE ="UPDATE clients SET name = ?, phone = ?, iin_bin = ?, note = ? WHERE id = ?";

    private final DataSource dataSource;

    public ClientRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** A blank query lists everyone; otherwise matches part of the name (any case), phone or IIN/BIN. */
    public List<Client> findClients(String query) {
        String text = query == null ? "" : query.strip();
        String pattern = "%" + text.toLowerCase(Locale.ROOT) + "%";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SEARCH)) {
            select.setString(1, text);
            select.setString(2, pattern);
            select.setString(3, "%" + text + "%");
            select.setString(4, "%" + text + "%");
            try (ResultSet rows = select.executeQuery()) {
                List<Client> clients = new ArrayList<>();
                while (rows.next()) {
                    clients.add(readClient(rows));
                }
                return clients;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot search clients", e);
        }
    }

    public Optional<Client> findClient(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT_ONE)) {
            select.setLong(1, id);
            try (ResultSet row = select.executeQuery()) {
                return row.next() ? Optional.of(readClient(row)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read client " + id, e);
        }
    }

    public long insertClient(ClientForm form, LocalDate createdOn) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(INSERT, new String[] {"id"})) {
            bindForm(insert, form);
            insert.setDate(5, Date.valueOf(createdOn));
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot add a client", e);
        }
    }

    /** All or none, in one database transaction. */
    public void insertClients(List<ClientForm> forms, LocalDate createdOn) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                for (ClientForm form : forms) {
                    bindForm(insert, form);
                    insert.setDate(5, Date.valueOf(createdOn));
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot import clients", e);
        }
    }

    public void updateClient(long id, ClientForm form) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement(UPDATE)) {
            bindForm(update, form);
            update.setLong(5, id);
            update.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Cannot update client " + id, e);
        }
    }

    /** False when the client still has debts: their history must stay attached to a name. */
    public boolean deleteClientWithoutDebts(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement delete = connection.prepareStatement(DELETE_WITHOUT_DEBTS)) {
            delete.setLong(1, id);
            delete.setLong(2, id);
            return delete.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new PersistenceException("Cannot delete client " + id, e);
        }
    }

    private static void bindForm(PreparedStatement statement, ClientForm form) throws SQLException {
        statement.setString(1, form.nameOrNull());
        statement.setString(2, form.phoneOrNull());
        statement.setString(3, form.iinBinOrNull());
        statement.setString(4, form.noteOrNull());
    }

    private static Client readClient(ResultSet row) throws SQLException {
        return new Client(row.getLong("id"), row.getString("name"), row.getString("phone"),
                row.getString("iin_bin"), row.getString("note"), row.getDate("created_on").toLocalDate());
    }
}
