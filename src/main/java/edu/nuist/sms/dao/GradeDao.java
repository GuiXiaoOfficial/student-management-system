package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Course;
import edu.nuist.sms.entity.Grade;
import edu.nuist.sms.entity.GradeFilter;
import edu.nuist.sms.entity.Student;
import edu.nuist.sms.entity.Teacher;
import edu.nuist.sms.entity.TeachingAssignment;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public final class GradeDao {
    private static final String ASSIGNMENT_JOIN =
            " FROM grade g JOIN teaching_assignment a ON a.id = g.teaching_assignment_id";
    private static final String GRADE_NOT_MISSING = "SELECT g.id" + ASSIGNMENT_JOIN + " WHERE g.id = ?";
    private static final String OWNER = " AND a.teacher_id = ?";
    private final ConnectionProvider connections;

    public GradeDao(ConnectionProvider connections) {
        this.connections = connections;
    }

    public List<Grade> search(GradeFilter filter, BigDecimal min, BigDecimal max, Long teacherId, Long studentId,
                              boolean exactStudentNo) throws IOException, SQLException {
        var criteria = new JdbcSupport.Filters();
        criteria.equalTo("a.teacher_id", teacherId);
        criteria.equalTo("g.student_id", studentId);
        if (exactStudentNo) {
            criteria.equalTo("s.student_no", optional(filter.studentNo()));
        } else {
            criteria.contains("s.student_no", filter.studentNo());
        }
        criteria.contains("s.full_name", filter.studentName());
        criteria.equalTo("b.class_no", optional(filter.classNo()));
        criteria.equalTo("c.course_no", optional(filter.courseNo()));
        criteria.equalTo("t.teacher_no", optional(filter.teacherNo()));
        criteria.equalTo("a.academic_term", optional(filter.term()));
        criteria.atLeast("g.score", min);
        criteria.atMost("g.score", max);
        String sql = """
                SELECT g.id, g.student_id, s.student_no, s.full_name, a.id AS assignment_id,
                       a.teacher_id, t.teacher_no, t.full_name AS teacher_name,
                       a.course_id, c.course_no, c.course_name,
                       a.class_id, b.class_no, b.class_name, a.academic_term, g.score"""
                + ASSIGNMENT_JOIN + " " + """
                 JOIN student s ON s.id = g.student_id
                 JOIN teacher t ON t.id = a.teacher_id
                 JOIN course c ON c.id = a.course_id
                 JOIN class_info b ON b.id = a.class_id"""
                + criteria.where() + " ORDER BY a.academic_term DESC, b.class_no, c.course_no, s.student_no, g.id";
        return JdbcSupport.query(connections, sql, criteria.parameters(), row -> {
            var teacher = new Teacher(row.getLong("teacher_id"), row.getString("teacher_no"),
                    row.getString("teacher_name"));
            var course = new Course(row.getLong("course_id"), row.getString("course_no"),
                    row.getString("course_name"));
            var classInfo = new ClassInfo(row.getLong("class_id"), row.getString("class_no"),
                    row.getString("class_name"));
            var assignment = new TeachingAssignment(row.getLong("assignment_id"), teacher, course, classInfo,
                    row.getString("academic_term"));
            return new Grade(row.getLong("id"), row.getLong("student_id"), row.getString("student_no"),
                    row.getString("full_name"), assignment, row.getBigDecimal("score"));
        });
    }

    public List<Student> eligibleStudents(long assignmentId, Long teacherId) throws IOException, SQLException {
        String sql = """
                SELECT s.id, s.student_no, s.full_name, b.id AS class_id, b.class_no, b.class_name
                FROM teaching_assignment a JOIN student s ON s.class_id = a.class_id
                JOIN class_info b ON b.id = a.class_id WHERE a.id = ?"""
                + ownerClause(teacherId) + " ORDER BY s.student_no, s.id";
        List<Object> parameters = teacherId == null ? List.of(assignmentId) : List.of(assignmentId, teacherId);
        return JdbcSupport.query(connections, sql, parameters, row -> new Student(row.getLong("id"),
                row.getString("student_no"), row.getString("full_name"),
                new ClassInfo(row.getLong("class_id"), row.getString("class_no"), row.getString("class_name"))));
    }

    public boolean insert(long assignmentId, long studentId, BigDecimal score, Long teacherId)
            throws IOException, SQLException {
        String sql = """
                INSERT INTO grade (teaching_assignment_id, student_id, score)
                SELECT a.id, s.id, ? FROM teaching_assignment a
                JOIN student s ON s.class_id = a.class_id WHERE a.id = ? AND s.id = ?"""
                + ownerClause(teacherId);
        return (teacherId == null ? JdbcSupport.write(connections, sql, score, assignmentId, studentId)
                : JdbcSupport.write(connections, sql, score, assignmentId, studentId, teacherId)) > 0;
    }

    public boolean updateScore(long id, BigDecimal score, Long teacherId) throws IOException, SQLException {
        String sql = """
                UPDATE grade g JOIN teaching_assignment a ON a.id = g.teaching_assignment_id
                SET g.score = ? WHERE g.id = ?""" + ownerClause(teacherId);
        try (Connection connection = connections.open()) {
            if (teacherId == null) {
                return JdbcSupport.write(connection, sql, score, id) > 0
                        || !JdbcSupport.query(connection, GRADE_NOT_MISSING, List.of(id), row -> row.getLong("id"))
                                .isEmpty();
            }
            return JdbcSupport.write(connection, sql, score, id, teacherId) > 0
                    || !JdbcSupport.query(connection, GRADE_NOT_MISSING + OWNER, List.of(id, teacherId),
                            row -> row.getLong("id")).isEmpty();
        }
    }

    public boolean delete(long id) throws IOException, SQLException {
        return JdbcSupport.write(connections, "DELETE FROM grade WHERE id = ?", id) > 0;
    }

    private static String ownerClause(Long teacherId) {
        return teacherId == null ? "" : OWNER;
    }

    private static String optional(String value) {
        return value.isEmpty() ? null : value;
    }
}
