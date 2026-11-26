package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.entity.GradeFilter;
import edu.nuist.sms.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static edu.nuist.sms.service.TestAccounts.*;
import static org.junit.jupiter.api.Assertions.*;

class GradeServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final SmsServices services = new SmsServices(jdbc);
    private final GradeService grades = services.grades();

    @Test
    void adminRecordsAnExactDecimalScoreOnlyForAStudentInTheAssignmentClass() throws Exception {
        signedIn(ADMIN);
        jdbc.updateCount(1);

        grades.create(31, 60, " 92.50 ");

        var call = jdbc.calls().getLast();
        assertTrue(call.sql().contains("JOIN student s ON s.class_id = a.class_id WHERE a.id = ? AND s.id = ?"));
        assertEquals(Map.of(1, new BigDecimal("92.50"), 2, 31L, 3, 60L), call.parameters());
        assertEquals(List.of("statement", "connection"), jdbc.closedResources().subList(3, 5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "100.00"})
    void allowsInclusiveScoreLimits(String value) throws Exception {
        signedIn(ADMIN);
        jdbc.updateCount(1);

        grades.create(31, 60, value);
        assertEquals(new BigDecimal(value).setScale(2), jdbc.calls().getLast().parameters().get(1));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "-0.01", "100.01", "91.123", "1e2", "NaN", "四十"})
    void refusesMissingInvalidOrOutOfRangeScores(String invalid) {
        signedIn(ADMIN);
        assertThrows(ServiceException.class, () -> grades.create(31, 60, invalid));
        assertEquals(1, jdbc.calls().size());
    }

    @Test
    void rejectsMissingStudentAndAssignmentSelections() {
        signedIn(ADMIN);
        jdbc.rows(List.of(row(ADMIN)));

        assertTrue(assertThrows(ServiceException.class, () -> grades.create(31, 0, "60"))
                .getMessage().contains("学生"));
        assertTrue(assertThrows(ServiceException.class, () -> grades.create(0, 60, "60"))
                .getMessage().contains("授课安排"));
        assertEquals(2, jdbc.calls().size());
    }

    @Test
    void rejectsNonexistentOrMismatchedStudentAndAssignment() {
        signedIn(ADMIN);
        jdbc.updateCount(0);
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.updateCount(0);

        assertThrows(ServiceException.class, () -> grades.create(31, 999, "60"));
        assertThrows(ServiceException.class, () -> grades.create(999, 60, "60"));
        assertEquals(4, jdbc.calls().size());
    }

    @Test
    void translatesDuplicateAndConcurrentForeignKeyFailures() {
        signedIn(ADMIN);
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.failWith(new SQLException("fk", "23000", 1452));

        assertTrue(assertThrows(ServiceException.class, () -> grades.create(31, 60, "60"))
                .getMessage().contains("已有成绩"));
        assertTrue(assertThrows(ServiceException.class, () -> grades.create(31, 60, "60"))
                .getMessage().contains("已变更"));
    }

    @Test
    void teacherCannotRecordUsingAForgedAssignmentOrGetItsStudentChoices() throws Exception {
        signedIn(TEACHER);
        jdbc.rows(List.of());
        jdbc.rows(List.of(row(TEACHER)));
        jdbc.updateCount(0);

        assertTrue(grades.eligibleStudents(999).isEmpty());
        assertThrows(ServiceException.class, () -> grades.create(999, 60, "81"));
        assertEquals(Map.of(1, 999L, 2, 40L), jdbc.calls().get(1).parameters());
        assertTrue(jdbc.calls().getLast().sql().contains("AND a.teacher_id = ?"));
        assertEquals(Map.of(1, new BigDecimal("81.00"), 2, 999L, 3, 60L, 4, 40L),
                jdbc.calls().getLast().parameters());
    }

    @Test
    void teacherAssignmentChoicesUseSessionIdentity() throws Exception {
        signedIn(TEACHER);
        jdbc.rows(List.of());
        grades.availableAssignments();
        assertEquals(Map.of(1, 40L), jdbc.calls().getLast().parameters());
    }

    @Test
    void teacherCanModifyTheScoreOnlyAndCanSaveUnchangedValueInOwnScope() throws Exception {
        signedIn(TEACHER);
        jdbc.updateCount(0);
        jdbc.rows(List.of(Map.of("id", 7L)));

        grades.updateScore(7, "90");
        var update = jdbc.calls().get(1);
        assertTrue(update.sql().contains("SET g.score = ? WHERE g.id = ? AND a.teacher_id = ?"));
        assertEquals(Map.of(1, new BigDecimal("90.00"), 2, 7L, 3, 40L), update.parameters());
        assertEquals(Map.of(1, 7L, 2, 40L), jdbc.calls().getLast().parameters());
    }

    @Test
    void forgedGradeIdCannotModifyAnotherTeachersRecord() {
        signedIn(TEACHER);
        jdbc.updateCount(0);
        jdbc.rows(List.of());
        assertThrows(ServiceException.class, () -> grades.updateScore(777, "90"));
        assertEquals(Map.of(1, 777L, 2, 40L), jdbc.calls().getLast().parameters());
    }

    @Test
    void adminCanDeleteOneGradeAndReceivesChineseConstraintMessage() throws Exception {
        signedIn(ADMIN);
        jdbc.updateCount(1);
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.failWith(new SQLException("fk", "23000", 1451));

        grades.delete(7);
        assertEquals("DELETE FROM grade WHERE id = ?", jdbc.calls().get(1).sql());
        assertTrue(assertThrows(ServiceException.class, () -> grades.delete(7))
                .getMessage().contains("数据库拒绝删除"));
    }

    @Test
    void studentCannotWriteAndTeacherCannotDelete() {
        signedIn(STUDENT);
        jdbc.rows(List.of(row(STUDENT)));
        jdbc.rows(List.of(row(STUDENT)));
        assertThrows(ServiceException.class, () -> grades.create(31, 60, "60"));
        assertThrows(ServiceException.class, () -> grades.updateScore(31, "60"));
        assertThrows(ServiceException.class, () -> grades.delete(31));
        signedIn(TEACHER);
        assertThrows(ServiceException.class, () -> grades.delete(31));
        assertTrue(jdbc.calls().stream().allMatch(call -> call.sql().contains("FROM sys_user")));
    }

    @Test
    void adminQueriesSchoolWideAndMayCombineAllFilters() throws Exception {
        signedIn(ADMIN);
        jdbc.rows(List.of(gradeRow("80.50")));
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.rows(List.of());

        var data = grades.search(GradeFilter.ALL);
        assertEquals(new BigDecimal("80.50"), data.getFirst().score());
        assertEquals("B01", data.getFirst().assignment().classInfo().classNo());
        assertTrue(jdbc.calls().get(1).sql().contains("a.id = g.teaching_assignment_id JOIN student"));
        assertFalse(jdbc.calls().get(1).sql().contains("WHERE"));
        grades.search(new GradeFilter("S_0", "王%", "B01", "C01", "T01", "2026-2027-1", "60", "90.20"));
        assertEquals(Map.of(1, "%S!_0%", 2, "%王!%%", 3, "B01", 4, "C01", 5, "T01", 6, "2026-2027-1",
                7, new BigDecimal("60.00"), 8, new BigDecimal("90.20")), jdbc.calls().getLast().parameters());
    }

    @Test
    void teacherFiltersCannotExpandBeyondSessionScope() throws Exception {
        signedIn(TEACHER);
        jdbc.rows(List.of());
        grades.search(new GradeFilter("", "", "", "", "T-OTHER", "", "", ""));
        assertTrue(jdbc.calls().getLast().sql().contains("WHERE a.teacher_id = ? AND t.teacher_no = ?"));
        assertEquals(Map.of(1, 40L, 2, "T-OTHER"), jdbc.calls().getLast().parameters());
    }

    @Test
    void studentSearchAndStatisticsRemainLimitedToOwnStudentId() throws Exception {
        signedIn(STUDENT);
        jdbc.rows(List.of());
        jdbc.rows(List.of(row(STUDENT)));
        jdbc.rows(List.of());
        var other = new GradeFilter("S-OTHER", "", "", "", "", "", "", "");

        grades.search(other);
        var stats = grades.statistics(other);
        assertEquals(Map.of(1, 60L, 2, "%S-OTHER%"), jdbc.calls().get(1).parameters());
        assertTrue(jdbc.calls().getLast().sql().contains("WHERE g.student_id = ? AND s.student_no = ?"));
        assertEquals(Map.of(1, 60L, 2, "S-OTHER"), jdbc.calls().getLast().parameters());
        assertEquals(0, stats.overall().students());
    }

    @Test
    void statisticsCombineScopeAndAllSelectedFieldsOnOneSnapshot() throws Exception {
        signedIn(TEACHER);
        jdbc.rows(List.of(gradeRow("88.00"), gradeRow(null)));
        var stats = grades.statistics(new GradeFilter("S60", "", "B01", "C01", "T01", "2026-2027-1", "", ""));
        assertEquals(Map.of(1, 40L, 2, "S60", 3, "B01", 4, "C01", 5, "T01", 6, "2026-2027-1"),
                jdbc.calls().getLast().parameters());
        assertEquals(1, stats.overall().records());
        assertEquals(new BigDecimal("88.00"), stats.classes().getFirst().summary().average());
        assertEquals("2026-2027-1", stats.terms().getFirst().code());
    }

    @Test
    void invalidRangeAndExpiredSessionFailBeforeGradeQuery() {
        signedIn(ADMIN);
        assertThrows(ServiceException.class,
                () -> grades.search(new GradeFilter("", "", "", "", "", "", "91", "90")));
        jdbc.rows(List.of(row(disabled(ADMIN))));
        assertThrows(ServiceException.class, () -> grades.search(GradeFilter.ALL));
        assertTrue(services.session().currentUser().isEmpty());
        assertThrows(ServiceException.class, () -> grades.statistics(GradeFilter.ALL));
        assertEquals(2, jdbc.calls().size());
    }

    private void signedIn(User account) {
        services.session().signIn(account);
        jdbc.rows(List.of(row(account)));
    }

    static Map<String, Object> gradeRow(String score) {
        var row = new HashMap<String, Object>(Map.ofEntries(
                Map.entry("id", 7L), Map.entry("student_id", 60L), Map.entry("student_no", "S60"),
                Map.entry("full_name", "学生甲"), Map.entry("assignment_id", 31L), Map.entry("teacher_id", 40L),
                Map.entry("teacher_no", "T01"), Map.entry("teacher_name", "教师甲"), Map.entry("class_id", 1L),
                Map.entry("class_no", "B01"), Map.entry("class_name", "一班"), Map.entry("course_id", 1L),
                Map.entry("course_no", "C01"), Map.entry("course_name", "课程甲"),
                Map.entry("academic_term", "2026-2027-1")));
        row.put("score", score == null ? null : new BigDecimal(score));
        return row;
    }
}
