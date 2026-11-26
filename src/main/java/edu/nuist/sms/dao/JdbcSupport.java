package edu.nuist.sms.dao;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;

final class JdbcSupport {
    private JdbcSupport() {
    }

    static String containsPattern(String term) {
        return "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    static boolean existsById(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    static <T> List<T> query(ConnectionProvider connections, String sql, List<Object> parameters, RowMapper<T> mapper)
            throws IOException, SQLException {
        try (Connection connection = connections.open()) {
            return query(connection, sql, parameters, mapper);
        }
    }

    static <T> List<T> query(Connection connection, String sql, List<Object> parameters, RowMapper<T> mapper)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(mapper.map(result));
                }
                return rows;
            }
        }
    }

    static int write(ConnectionProvider connections, String sql, Object... parameters)
            throws IOException, SQLException {
        try (Connection connection = connections.open()) {
            return write(connection, sql, Arrays.asList(parameters));
        }
    }

    static boolean updateById(ConnectionProvider connections, String sql, String existenceQuery, long id,
                              Object... values) throws IOException, SQLException {
        List<Object> parameters = new ArrayList<>(Arrays.asList(values));
        parameters.add(id);
        try (Connection connection = connections.open()) {
            return write(connection, sql, parameters) > 0 || existsById(connection, existenceQuery, id);
        }
    }

    private static int write(Connection connection, String sql, List<Object> parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, parameters);
            return statement.executeUpdate();
        }
    }

    static int write(Connection connection, String sql, Object... parameters) throws SQLException {
        return write(connection, sql, Arrays.asList(parameters));
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws SQLException {
        int index = 1;
        for (Object parameter : parameters) {
            switch (parameter) {
                case null -> statement.setNull(index, Types.BIGINT);
                case String text -> statement.setString(index, text);
                case Long id -> statement.setLong(index, id);
                case Boolean value -> statement.setBoolean(index, value);
                case BigDecimal value -> statement.setBigDecimal(index, value);
                default -> throw new IllegalArgumentException("Unsupported JDBC parameter type");
            }
            index++;
        }
    }

    @FunctionalInterface
    interface RowMapper<T> {
        T map(ResultSet result) throws SQLException;
    }

    // Column names are SQL literals supplied by the DAO.
    static final class Filters {
        private final StringJoiner clauses = new StringJoiner(" AND ", " WHERE ", "").setEmptyValue("");
        private final List<Object> parameters = new ArrayList<>();

        void contains(String column, String text) {
            if (!text.isEmpty()) {
                clauses.add(column + " LIKE ? ESCAPE '!'");
                parameters.add(containsPattern(text));
            }
        }

        void equalTo(String column, Object value) {
            compare(column, " = ?", value);
        }

        void atLeast(String column, BigDecimal value) {
            compare(column, " >= ?", value);
        }

        void atMost(String column, BigDecimal value) {
            compare(column, " <= ?", value);
        }

        private void compare(String column, String operator, Object value) {
            if (value != null) {
                clauses.add(column + operator);
                parameters.add(value);
            }
        }

        String where() {
            return clauses.toString();
        }

        List<Object> parameters() {
            return parameters;
        }
    }
}
