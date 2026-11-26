package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Student;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

public final class StudentDao {
    private final ConnectionProvider connections;

    public StudentDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<Student> search(String studentNo, String fullName, Long classId) throws IOException, SQLException {
        StringJoiner filters = new StringJoiner(" AND ", " WHERE ", "").setEmptyValue("");
        if (!studentNo.isEmpty()) {
            filters.add("s.student_no LIKE ? ESCAPE '!'");
        }
        if (!fullName.isEmpty()) {
            filters.add("s.full_name LIKE ? ESCAPE '!'");
        }
        if (classId != null) {
            filters.add("s.class_id = ?");
        }
        String sql = """
                SELECT s.id, s.student_no, s.full_name, s.class_id, c.class_no, c.class_name
                FROM student s JOIN class_info c ON c.id = s.class_id"""
                + filters + " ORDER BY s.student_no, s.id";

        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int parameter = 1;
            if (!studentNo.isEmpty()) {
                statement.setString(parameter++, JdbcSupport.containsPattern(studentNo));
            }
            if (!fullName.isEmpty()) {
                statement.setString(parameter++, JdbcSupport.containsPattern(fullName));
            }
            if (classId != null) {
                statement.setLong(parameter, classId);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<Student> students = new ArrayList<>();
                while (result.next()) {
                    ClassInfo classInfo = new ClassInfo(result.getLong("class_id"),
                            result.getString("class_no"), result.getString("class_name"));
                    students.add(new Student(result.getLong("id"), result.getString("student_no"),
                            result.getString("full_name"), classInfo));
                }
                return students;
            }
        }
    }

    public int insert(String studentNo, String fullName, long classId) throws IOException, SQLException {
        String sql = "INSERT INTO student (student_no, full_name, class_id) VALUES (?, ?, ?)";
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentNo);
            statement.setString(2, fullName);
            statement.setLong(3, classId);
            return statement.executeUpdate();
        }
    }

    public Optional<Student> findById(long id) throws IOException, SQLException {
        return JdbcSupport.query(connections, """
                SELECT s.id, s.student_no, s.full_name, s.class_id, c.class_no, c.class_name
                FROM student s JOIN class_info c ON c.id = s.class_id WHERE s.id = ?""",
                List.of(id), row -> new Student(row.getLong("id"), row.getString("student_no"),
                        row.getString("full_name"), new ClassInfo(row.getLong("class_id"),
                        row.getString("class_no"), row.getString("class_name")))).stream().findFirst();
    }

    public boolean update(long id, String studentNo, String fullName, long classId)
            throws IOException, SQLException {
        String sql = "UPDATE student SET student_no = ?, full_name = ?, class_id = ? WHERE id = ?";
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentNo);
            statement.setString(2, fullName);
            statement.setLong(3, classId);
            statement.setLong(4, id);
            return statement.executeUpdate() > 0
                    || JdbcSupport.existsById(connection, "SELECT 1 FROM student WHERE id = ?", id);
        }
    }

    public boolean delete(long id) throws IOException, SQLException {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM student WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }
}
