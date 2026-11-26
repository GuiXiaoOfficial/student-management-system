package edu.nuist.sms.dao;

import edu.nuist.sms.entity.Teacher;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class TeacherDao {
    private final ConnectionProvider connections;

    public TeacherDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<Teacher> search(String number, String name) throws IOException, SQLException {
        JdbcSupport.Filters filters = new JdbcSupport.Filters();
        filters.contains("teacher_no", number);
        filters.contains("full_name", name);
        return JdbcSupport.query(connections, "SELECT id, teacher_no, full_name FROM teacher"
                        + filters.where() + " ORDER BY teacher_no, id", filters.parameters(),
                result -> new Teacher(result.getLong("id"), result.getString("teacher_no"),
                        result.getString("full_name")));
    }

    public int insert(String number, String name) throws IOException, SQLException {
        return JdbcSupport.write(connections, "INSERT INTO teacher (teacher_no, full_name) VALUES (?, ?)",
                number, name);
    }

    public Optional<Teacher> findById(long id) throws IOException, SQLException {
        return JdbcSupport.query(connections, "SELECT id, teacher_no, full_name FROM teacher WHERE id = ?",
                List.of(id), row -> new Teacher(row.getLong("id"), row.getString("teacher_no"),
                        row.getString("full_name"))).stream().findFirst();
    }

    public boolean update(long id, String number, String name) throws IOException, SQLException {
        return JdbcSupport.updateById(connections, "UPDATE teacher SET teacher_no = ?, full_name = ? WHERE id = ?",
                "SELECT 1 FROM teacher WHERE id = ?", id, number, name);
    }

    public boolean delete(long id) throws IOException, SQLException {
        return JdbcSupport.write(connections, "DELETE FROM teacher WHERE id = ?", id) > 0;
    }
}
