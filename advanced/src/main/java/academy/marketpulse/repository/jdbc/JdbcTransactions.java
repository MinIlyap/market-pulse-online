package academy.marketpulse.repository.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

final class JdbcTransactions {
    private JdbcTransactions() {
    }

    static void rollback(Connection connection, SQLException originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }
}
