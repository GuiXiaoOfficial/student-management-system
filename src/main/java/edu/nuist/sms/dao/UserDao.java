package edu.nuist.sms.dao;

import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class UserDao {
    private static final String FIELDS = "id, username, user_role, student_id, teacher_id, enabled";
    private final ConnectionProvider connections;

    public UserDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public Optional<Credentials> findCredentials(String username) throws IOException, SQLException {
        return JdbcSupport.query(connections, "SELECT " + FIELDS + ", password_hash FROM sys_user WHERE username = ?",
                List.of(username), row -> new Credentials(map(row), row.getString("password_hash")))
                .stream().findFirst();
    }

    public Optional<User> findById(long id) throws IOException, SQLException {
        return JdbcSupport.query(connections, "SELECT " + FIELDS + " FROM sys_user WHERE id = ?",
                List.of(id), UserDao::map).stream().findFirst();
    }

    public List<User> search(String username) throws IOException, SQLException {
        JdbcSupport.Filters filters = new JdbcSupport.Filters();
        filters.contains("username", username);
        return JdbcSupport.query(connections,
                "SELECT " + FIELDS + " FROM sys_user" + filters.where() + " ORDER BY username, id",
                filters.parameters(), UserDao::map);
    }

    public Connection open() throws IOException, SQLException {
        return connections.open();
    }

    public List<User> lockAccounts(Connection connection) throws SQLException {
        return JdbcSupport.query(connection, "SELECT " + FIELDS + " FROM sys_user ORDER BY id FOR UPDATE",
                List.of(), UserDao::map);
    }

    public void insert(Connection connection, String username, String hash, UserRole role, Long studentId,
                       Long teacherId) throws SQLException {
        JdbcSupport.write(connection, """
                INSERT INTO sys_user (username, password_hash, user_role, student_id, teacher_id)
                VALUES (?, ?, ?, ?, ?)""", username, hash, role.name(), studentId, teacherId);
    }

    public void update(Connection connection, long id, String username, UserRole role, Long studentId,
                       Long teacherId) throws SQLException {
        JdbcSupport.write(connection,
                "UPDATE sys_user SET username = ?, user_role = ?, student_id = ?, teacher_id = ? WHERE id = ?",
                username, role.name(), studentId, teacherId, id);
    }

    public void resetPassword(Connection connection, long id, String hash) throws SQLException {
        JdbcSupport.write(connection, "UPDATE sys_user SET password_hash = ? WHERE id = ?", hash, id);
    }

    public void setEnabled(Connection connection, long id, boolean enabled) throws SQLException {
        JdbcSupport.write(connection, "UPDATE sys_user SET enabled = ? WHERE id = ?", enabled, id);
    }

    public void delete(Connection connection, long id) throws SQLException {
        JdbcSupport.write(connection, "DELETE FROM sys_user WHERE id = ?", id);
    }

    private static User map(ResultSet row) throws SQLException {
        return new User(row.getLong("id"), row.getString("username"), UserRole.valueOf(row.getString("user_role")),
                row.getObject("student_id", Long.class), row.getObject("teacher_id", Long.class),
                row.getBoolean("enabled"));
    }

    public record Credentials(User user, String passwordHash) {
        @Override
        public String toString() {
            return "Credentials[redacted]";
        }
    }
}
