package edu.nuist.sms.service;

import edu.nuist.sms.dao.CourseDao;
import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.entity.Course;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final CourseService service = new CourseService(new CourseDao(jdbc), TestAccounts.adminGuard());

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t　"})
    void rejectsBlankNumberAndNameBeforeJdbc(String blank) {
        assertEquals("课程编号不能为空。",
                assertThrows(ServiceException.class, () -> service.create(blank, "姓名或名称")).getMessage());
        assertEquals("课程名称不能为空。",
                assertThrows(ServiceException.class, () -> service.update(7, "A01", blank)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void validatesFieldLengthsAndPreservesLeadingZeroes() throws Exception {
        String number = "0".repeat(32);
        String name = "𠮷".repeat(100);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number + "1", name))
                .getMessage().contains("32"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number, name + "字"))
                .getMessage().contains("100"));
        assertEquals(0, jdbc.openCount());

        jdbc.updateCount(1);
        service.create(" " + number + " ", name);
        assertEquals(List.of(new JdbcStub.Call("INSERT INTO course (course_no, course_name) VALUES (?, ?)",
                Map.of(1, number, 2, name))), jdbc.calls());
    }

    @Test
    void translatesDuplicateNumberWhenCreatingOrEditing() {
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        assertEquals("课程编号已存在，请使用其他编号。",
                assertThrows(ServiceException.class, () -> service.create("A01", "示例")).getMessage());
        assertEquals("课程编号已存在，请使用其他编号。",
                assertThrows(ServiceException.class, () -> service.update(7, "A01", "示例")).getMessage());
    }

    @Test
    void keepsOriginalNumberOnEditAndAcceptsAnUnchangedRow() throws Exception {
        jdbc.updateCount(0);
        jdbc.rows(List.of(Map.of()));

        service.update(7, "A01", "示例");
        assertEquals(List.of(
                new JdbcStub.Call("UPDATE course SET course_no = ?, course_name = ? WHERE id = ?",
                        Map.of(1, "A01", 2, "示例", 3, 7L)),
                new JdbcStub.Call("SELECT 1 FROM course WHERE id = ?", Map.of(1, 7L))
        ), jdbc.calls());
        assertEquals(1, jdbc.openCount());
    }

    @Test
    void combinesFuzzySearchTermsAndMapsTheResult() throws Exception {
        jdbc.rows(List.of(Map.of("id", 7L, "course_no", "A%01", "course_name", "示_例")));

        assertEquals(List.of(new Course(7, "A%01", "示_例")), service.search(" A% ", "示_"));
        assertEquals(List.of(new JdbcStub.Call("SELECT id, course_no, course_name FROM course"
                + " WHERE course_no LIKE ? ESCAPE '!' AND course_name LIKE ? ESCAPE '!'"
                + " ORDER BY course_no, id", Map.of(1, "%A!%%", 2, "%示!_%"))), jdbc.calls());
        assertEquals(List.of("result set", "statement", "connection"), jdbc.closedResources());
    }

    @Test
    void rejectsDeletionOfAReferencedRecord() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));

        assertEquals("该课程已关联授课安排，无法删除。",
                assertThrows(ServiceException.class, () -> service.delete(7)).getMessage());
        assertEquals(List.of(new JdbcStub.Call("DELETE FROM course WHERE id = ?", Map.of(1, 7L))),
                jdbc.calls());
        assertEquals(List.of("statement", "connection"), jdbc.closedResources());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveRecordIds(long id) {
        assertEquals("请选择有效的课程。",
                assertThrows(ServiceException.class, () -> service.update(id, "A01", "示例")).getMessage());
        assertEquals("请选择有效的课程。",
                assertThrows(ServiceException.class, () -> service.delete(id)).getMessage());
        assertEquals(0, jdbc.openCount());
    }
}
