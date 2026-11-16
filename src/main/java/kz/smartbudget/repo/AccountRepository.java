package kz.smartbudget.repo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import kz.smartbudget.model.Account;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {

    private static final String SELECT_ID = "SELECT id FROM accounts WHERE iban = ?";
    private static final String INSERT = "INSERT INTO accounts (iban, owner_label) VALUES (?, ?)";

    long findOrCreateId(Connection connection, Account account) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(SELECT_ID)) {
            select.setString(1, account.iban().value());
            try (ResultSet found = select.executeQuery()) {
                if (found.next()) {
                    return found.getLong(1);
                }
            }
        }
        try (PreparedStatement insert = connection.prepareStatement(INSERT, new String[] {"id"})) {
            insert.setString(1, account.iban().value());
            insert.setString(2, account.ownerLabel());
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }
}
