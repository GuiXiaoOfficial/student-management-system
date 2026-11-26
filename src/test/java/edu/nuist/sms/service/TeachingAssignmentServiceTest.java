package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.dao.TeachingAssignmentDao;
import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Course;
import edu.nuist.sms.entity.Teacher;
import edu.nuist.sms.entity.TeachingAssignment;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeachingAssignmentServiceTest {
    private static final String TERM = "2026-2027-1";
    private final JdbcStub jdbc = new JdbcStub();
    private final TeachingAssignmentService service = new TeachingAssignmentService(new TeachingAssignmentDao(jdbc), TestAccounts.adminGuard());

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsInvalidTeacherCourseAndClassSelections(Long id) {
        assertEquals("请选择有效的教师。",
                assertThrows(ServiceException.class, () -> service.create(id, 2L, 3L, TERM)).getMessage());
        assertEquals("请选择有效的课程。",
                assertThrows(ServiceException.class, () -> service.create(1L, id, 3L, TERM)).getMessage());
        assertEquals("请选择有效的班级。",
                assertThrows(ServiceException.class, () -> service.update(8, 1L, 2L, id, TERM)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t　"})
    void rejectsBlankTerm(String term) {
        assertEquals("学期不能为空。",
                assertThrows(ServiceException.class, () -> service.create(1L, 2L, 3L, term)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void enforcesSchemaTermLengthAndBindsAllFourFields() throws Exception {
        String term = "学".repeat(24);
        assertEquals("学期不能超过 24 个字符。",
                assertThrows(ServiceException.class, () -> service.create(1L, 2L, 3L, term + "期")).getMessage());
        assertEquals(0, jdbc.openCount());

        jdbc.updateCount(1);
        service.create(1L, 2L, 3L, " " + term + " ");
        assertEquals(List.of(new JdbcStub.Call(
                "INSERT INTO teaching_assignment (teacher_id, course_id, class_id, academic_term) VALUES (?, ?, ?, ?)",
                Map.of(1, 1L, 2, 2L, 3, 3L, 4, term))), jdbc.calls());
    }

    @ParameterizedTest
    @ValueSource(strings = {"fk_assignment_teacher", "fk_assignment_course", "fk_assignment_class"})
    void rejectsPositiveIdsNoLongerPresentWhenSaving(String foreignKey) {
        jdbc.failWith(new SQLException(foreignKey, "23000", 1452));

        assertEquals("所选教师、课程或班级已不存在，请重新打开编辑窗口并选择。",
                assertThrows(ServiceException.class, () -> service.update(8, 1L, 2L, 3L, TERM)).getMessage());
    }

    @Test
    void explainsDuplicateFourColumnKeyWhenCreatingOrEditing() {
        jdbc.failWith(new SQLException("duplicate uq_assignment", "23000", 1062));
        jdbc.failWith(new SQLException("duplicate uq_assignment", "23000", 1062));
        String expected = "同一教师、课程、班级和学期的授课安排已存在。";
        assertEquals(expected, assertThrows(ServiceException.class,
                () -> service.create(1L, 2L, 3L, TERM)).getMessage());
        assertEquals(expected, assertThrows(ServiceException.class,
                () -> service.update(8, 1L, 2L, 3L, TERM)).getMessage());
    }

    @Test
    void combinesRelatedIdsWithExactTermAndMapsJoinedResult() throws Exception {
        jdbc.rows(List.of(Map.ofEntries(
                Map.entry("id", 8L), Map.entry("teacher_id", 1L), Map.entry("teacher_no", "T01"),
                Map.entry("full_name", "张老师"), Map.entry("course_id", 2L), Map.entry("course_no", "C01"),
                Map.entry("course_name", "数据库"), Map.entry("class_id", 3L), Map.entry("class_no", "B01"),
                Map.entry("class_name", "软件一班"), Map.entry("academic_term", TERM))));

        assertEquals(List.of(new TeachingAssignment(8, new Teacher(1, "T01", "张老师"),
                new Course(2, "C01", "数据库"), new ClassInfo(3, "B01", "软件一班"), TERM)),
                service.search(1L, 2L, 3L, " " + TERM + " "));
        JdbcStub.Call call = jdbc.calls().getFirst();
        assertTrue(call.sql().contains("FROM teaching_assignment a JOIN teacher t ON t.id = a.teacher_id"
                + " JOIN course c ON c.id = a.course_id JOIN class_info b ON b.id = a.class_id"
                + " WHERE a.teacher_id = ? AND a.course_id = ? AND a.class_id = ? AND a.academic_term = ?"));
        assertEquals(Map.of(1, 1L, 2, 2L, 3, 3L, 4, TERM), call.parameters());
        assertEquals(List.of("result set", "statement", "connection"), jdbc.closedResources());
    }

    @Test
    void bindsOnlySelectedFiltersInOrder() throws Exception {
        jdbc.rows(List.of());
        jdbc.rows(List.of());
        assertTrue(service.search(null, null, null, " ").isEmpty());
        assertTrue(service.search(null, 2L, null, TERM).isEmpty());

        assertTrue(jdbc.calls().get(0).parameters().isEmpty());
        assertTrue(jdbc.calls().get(1).sql().contains("WHERE a.course_id = ? AND a.academic_term = ?"));
        assertEquals(Map.of(1, 2L, 2, TERM), jdbc.calls().get(1).parameters());
    }

    @Test
    void keepsExistingAssignmentIdWhenChangingFields() throws Exception {
        jdbc.updateCount(1);
        service.update(8, 1L, 2L, 3L, TERM);
        assertEquals(List.of(new JdbcStub.Call(
                "UPDATE teaching_assignment SET teacher_id = ?, course_id = ?, class_id = ?, academic_term = ? WHERE id = ?",
                Map.of(1, 1L, 2, 2L, 3, 3L, 4, TERM, 5, 8L))), jdbc.calls());
    }

    @Test
    void protectsAssignmentsWithGradesAndReportsStaleSelections() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));
        jdbc.updateCount(0);
        assertEquals("该授课安排已关联成绩，无法删除。",
                assertThrows(ServiceException.class, () -> service.delete(8)).getMessage());
        assertEquals("该授课安排已不存在，请刷新列表。",
                assertThrows(ServiceException.class, () -> service.delete(8)).getMessage());
        JdbcStub.Call delete = new JdbcStub.Call("DELETE FROM teaching_assignment WHERE id = ?", Map.of(1, 8L));
        assertEquals(List.of(delete, delete), jdbc.calls());
    }
}
