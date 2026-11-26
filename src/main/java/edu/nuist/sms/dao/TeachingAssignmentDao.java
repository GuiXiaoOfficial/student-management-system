package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Course;
import edu.nuist.sms.entity.Teacher;
import edu.nuist.sms.entity.TeachingAssignment;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public final class TeachingAssignmentDao {
    private static final String SELECT = """
            SELECT a.id, a.teacher_id, t.teacher_no, t.full_name,
                   a.course_id, c.course_no, c.course_name,
                   a.class_id, b.class_no, b.class_name, a.academic_term
            FROM teaching_assignment a
            JOIN teacher t ON t.id = a.teacher_id
            JOIN course c ON c.id = a.course_id
            JOIN class_info b ON b.id = a.class_id""";

    private final ConnectionProvider connections;

    public TeachingAssignmentDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<TeachingAssignment> search(Long teacherId, Long courseId, Long classId, String term)
            throws IOException, SQLException {
        JdbcSupport.Filters filters = new JdbcSupport.Filters();
        filters.equalTo("a.teacher_id", teacherId);
        filters.equalTo("a.course_id", courseId);
        filters.equalTo("a.class_id", classId);
        filters.equalTo("a.academic_term", term.isEmpty() ? null : term);
        return JdbcSupport.query(connections, SELECT + filters.where()
                        + " ORDER BY a.academic_term DESC, t.teacher_no, c.course_no, b.class_no, a.id",
                filters.parameters(), result -> new TeachingAssignment(result.getLong("id"),
                        new Teacher(result.getLong("teacher_id"), result.getString("teacher_no"),
                                result.getString("full_name")),
                        new Course(result.getLong("course_id"), result.getString("course_no"),
                                result.getString("course_name")),
                        new ClassInfo(result.getLong("class_id"), result.getString("class_no"),
                                result.getString("class_name")),
                        result.getString("academic_term")));
    }

    public int insert(long teacherId, long courseId, long classId, String term) throws IOException, SQLException {
        return JdbcSupport.write(connections,
                "INSERT INTO teaching_assignment (teacher_id, course_id, class_id, academic_term) VALUES (?, ?, ?, ?)",
                teacherId, courseId, classId, term);
    }

    public boolean update(long id, long teacherId, long courseId, long classId, String term)
            throws IOException, SQLException {
        return JdbcSupport.updateById(connections, """
                UPDATE teaching_assignment SET teacher_id = ?, course_id = ?, class_id = ?, academic_term = ?
                WHERE id = ?""", "SELECT 1 FROM teaching_assignment WHERE id = ?", id,
                teacherId, courseId, classId, term);
    }

    public boolean delete(long id) throws IOException, SQLException {
        return JdbcSupport.write(connections, "DELETE FROM teaching_assignment WHERE id = ?", id) > 0;
    }
}
