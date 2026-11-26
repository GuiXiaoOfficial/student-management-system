package edu.nuist.sms.service;

import edu.nuist.sms.dao.TeacherDao;
import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.entity.Teacher;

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

class TeacherServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final TeacherService service = new TeacherService(new TeacherDao(jdbc), TestAccounts.adminGuard());

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t　"})
    void rejectsBlankNumberAndNameBeforeJdbc(String blank) {
        assertEquals("教师编号不能为空。",
                assertThrows(ServiceException.class, () -> service.create(blank, "姓名或名称")).getMessage());
        assertEquals("姓名不能为空。",
                assertThrows(ServiceException.class, () -> service.update(7, "A01", blank)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void validatesFieldLengthsAndPreservesLeadingZeroes() throws Exception {
        String number = "0".repeat(32);
        String name = "𠮷".repeat(80);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number + "1", name))
                .getMessage().contains("32"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number, name + "字"))
                .getMessage().contains("80"));
        assertEquals(0, jdbc.openCount());

        jdbc.updateCount(1);
        service.create(" " + number + " ", name);
        assertEquals(List.of(new JdbcStub.Call("INSERT INTO teacher (teacher_no, full_name) VALUES (?, ?)",
                Map.of(1, number, 2, name))), jdbc.calls());
    }

    @Test
    void translatesDuplicateNumberWhenCreatingOrEditing() {
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        assertEquals("教师编号已存在，请使用其他编号。",
                assertThrows(ServiceException.class, () -> service.create("A01", "示例")).getMessage());
        assertEquals("教师编号已存在，请使用其他编号。",
                assertThrows(ServiceException.class, () -> service.update(7, "A01", "示例")).getMessage());
    }

    @Test
    void keepsOriginalNumberOnEditAndAcceptsAnUnchangedRow() throws Exception {
        jdbc.updateCount(0);
        jdbc.rows(List.of(Map.of()));

        service.update(7, "A01", "示例");
        assertEquals(List.of(
                new JdbcStub.Call("UPDATE teacher SET teacher_no = ?, full_name = ? WHERE id = ?",
                        Map.of(1, "A01", 2, "示例", 3, 7L)),
                new JdbcStub.Call("SELECT 1 FROM teacher WHERE id = ?", Map.of(1, 7L))
        ), jdbc.calls());
        assertEquals(1, jdbc.openCount());
    }

    @Test
    void combinesFuzzySearchTermsAndMapsTheResult() throws Exception {
        jdbc.rows(List.of(Map.of("id", 7L, "teacher_no", "A%01", "full_name", "示_例")));

        assertEquals(List.of(new Teacher(7, "A%01", "示_例")), service.search(" A% ", "示_"));
        assertEquals(List.of(new JdbcStub.Call("SELECT id, teacher_no, full_name FROM teacher"
                + " WHERE teacher_no LIKE ? ESCAPE '!' AND full_name LIKE ? ESCAPE '!'"
                + " ORDER BY teacher_no, id", Map.of(1, "%A!%%", 2, "%示!_%"))), jdbc.calls());
        assertEquals(List.of("result set", "statement", "connection"), jdbc.closedResources());
    }

    @Test
    void rejectsDeletionOfAReferencedRecord() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));

        assertEquals("该教师已关联授课安排或系统账号，无法删除。",
                assertThrows(ServiceException.class, () -> service.delete(7)).getMessage());
        assertEquals(List.of(new JdbcStub.Call("DELETE FROM teacher WHERE id = ?", Map.of(1, 7L))),
                jdbc.calls());
        assertEquals(List.of("statement", "connection"), jdbc.closedResources());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveRecordIds(long id) {
        assertEquals("请选择有效的教师。",
                assertThrows(ServiceException.class, () -> service.update(id, "A01", "示例")).getMessage());
        assertEquals("请选择有效的教师。",
                assertThrows(ServiceException.class, () -> service.delete(id)).getMessage());
        assertEquals(0, jdbc.openCount());
    }
}
