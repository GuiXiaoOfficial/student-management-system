package edu.nuist.sms.dao;

import edu.nuist.sms.entity.Course;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public final class CourseDao {
    private final ConnectionProvider connections;

    public CourseDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<Course> search(String number, String name) throws IOException, SQLException {
        JdbcSupport.Filters filters = new JdbcSupport.Filters();
        filters.contains("course_no", number);
        filters.contains("course_name", name);
        return JdbcSupport.query(connections, "SELECT id, course_no, course_name FROM course"
                        + filters.where() + " ORDER BY course_no, id", filters.parameters(),
                result -> new Course(result.getLong("id"), result.getString("course_no"),
                        result.getString("course_name")));
    }

    public int insert(String number, String name) throws IOException, SQLException {
        return JdbcSupport.write(connections, "INSERT INTO course (course_no, course_name) VALUES (?, ?)",
                number, name);
    }

    public boolean update(long id, String number, String name) throws IOException, SQLException {
        return JdbcSupport.updateById(connections, "UPDATE course SET course_no = ?, course_name = ? WHERE id = ?",
                "SELECT 1 FROM course WHERE id = ?", id, number, name);
    }

    public boolean delete(long id) throws IOException, SQLException {
        return JdbcSupport.write(connections, "DELETE FROM course WHERE id = ?", id) > 0;
    }
}
