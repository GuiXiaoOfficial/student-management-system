package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ClassInfoDao {
    private final ConnectionProvider connections;

    public ClassInfoDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<ClassInfo> search(String keyword) throws IOException, SQLException {
        boolean filtered = !keyword.isEmpty();
        String sql = "SELECT id, class_no, class_name FROM class_info";
        if (filtered) {
            sql += " WHERE (class_no LIKE ? ESCAPE '!' OR class_name LIKE ? ESCAPE '!')";
        }
        sql += " ORDER BY class_no, id";

        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (filtered) {
                String pattern = JdbcSupport.containsPattern(keyword);
                statement.setString(1, pattern);
                statement.setString(2, pattern);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<ClassInfo> classes = new ArrayList<>();
                while (result.next()) {
                    classes.add(new ClassInfo(result.getLong("id"),
                            result.getString("class_no"), result.getString("class_name")));
                }
                return classes;
            }
        }
    }

    public int insert(String classNo, String className) throws IOException, SQLException {
        String sql = "INSERT INTO class_info (class_no, class_name) VALUES (?, ?)";
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, classNo);
            statement.setString(2, className);
            return statement.executeUpdate();
        }
    }

    public boolean update(long id, String classNo, String className) throws IOException, SQLException {
        String sql = "UPDATE class_info SET class_no = ?, class_name = ? WHERE id = ?";
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, classNo);
            statement.setString(2, className);
            statement.setLong(3, id);
            return statement.executeUpdate() > 0
                    || JdbcSupport.existsById(connection, "SELECT 1 FROM class_info WHERE id = ?", id);
        }
    }

    public boolean delete(long id) throws IOException, SQLException {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM class_info WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }
}
