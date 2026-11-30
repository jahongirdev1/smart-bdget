package kz.smartbudget.security;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Optional;
import javax.sql.DataSource;
import kz.smartbudget.repo.PersistenceException;
import org.springframework.stereotype.Repository;

/** The single row of {@code app_pin}: the app has one owner and one PIN. */
@Repository
public class PinRepository {

    record StoredPin(String hash, String salt, PinAttempts attempts) {
    }

    private static final String SELECT =
            "SELECT pin_hash, salt, failed_attempts, locked_until FROM app_pin WHERE id = 1";
    private static final String INSERT =
            "INSERT INTO app_pin (id, pin_hash, salt, failed_attempts) VALUES (1, ?, ?, 0)";
    private static final String UPDATE_ATTEMPTS =
            "UPDATE app_pin SET failed_attempts = ?, locked_until = ? WHERE id = 1";

    private final DataSource dataSource;

    public PinRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    Optional<StoredPin> findPin() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement select = connection.prepareStatement(SELECT);
             ResultSet row = select.executeQuery()) {
            if (!row.next()) {
                return Optional.empty();
            }
            Timestamp lockedUntil = row.getTimestamp("locked_until");
            return Optional.of(new StoredPin(row.getString("pin_hash"), row.getString("salt"),
                    new PinAttempts(row.getInt("failed_attempts"),
                            lockedUntil == null ? null : lockedUntil.toInstant())));
        } catch (SQLException e) {
            throw new PersistenceException("Cannot read the PIN", e);
        }
    }

    /** Replaces the PIN and clears failed attempts in one database transaction. */
    void replacePin(String hash, String salt) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM app_pin");
                 PreparedStatement insert = connection.prepareStatement(INSERT)) {
                delete.executeUpdate();
                insert.setString(1, hash);
                insert.setString(2, salt);
                insert.executeUpdate();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenceException("Cannot save the PIN", e);
        }
    }

    void saveAttempts(PinAttempts attempts) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement(UPDATE_ATTEMPTS)) {
            update.setInt(1, attempts.failedAttempts());
            if (attempts.lockedUntil() == null) {
                update.setNull(2, Types.TIMESTAMP);
            } else {
                update.setTimestamp(2, Timestamp.from(attempts.lockedUntil()));
            }
            update.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Cannot save PIN attempts", e);
        }
    }
}
