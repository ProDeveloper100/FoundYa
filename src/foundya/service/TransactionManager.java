package foundya.service;

import foundya.db.DatabaseManager;

import java.sql.Connection;
import java.sql.SQLException;

public class TransactionManager {
    private Connection connection;

    public void begin() throws SQLException {
        this.connection = DatabaseManager.getInstance().getConnection();
        this.connection.setAutoCommit(false);
    }

    public Connection getConnection() {
        return connection;
    }

    public void commit() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.commit();
            connection.setAutoCommit(true);
            connection.close();
        }
    }

    public void rollback() {
        if (connection != null) {
            try {
                if (!connection.isClosed()) {
                    connection.rollback();
                    connection.close();
                }
            } catch (SQLException e) {
                System.err.println("[TransactionManager] Rollback error: " + e.getMessage());
            }
        }
    }
}
