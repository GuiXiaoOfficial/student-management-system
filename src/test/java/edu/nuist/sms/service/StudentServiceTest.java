package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.dao.StudentDao;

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

class StudentServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final StudentService service = new StudentService(new StudentDao(jdbc), TestAccounts.adminGuard());

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t　 "})
    void rejectsBlankStudentFieldsBeforeOpeningConnection(String blank) {
        assertEquals("学号不能为空。",
                assertThrows(ServiceException.class, () -> service.create(blank, "王宁", 3L)).getMessage());
        assertEquals("姓名不能为空。",
                assertThrows(ServiceException.class, () -> service.update(7, "S01", blank, 3L)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void enforcesStudentFieldLengths() throws Exception {
        String number = "0".repeat(32);
        String name = "𠮷".repeat(80);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number + "1", name, 3L))
                .getMessage().contains("32"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(number, name + "张", 3L))
                .getMessage().contains("80"));
        assertEquals(0, jdbc.openCount());

        jdbc.updateCount(1);
        service.create(number, name, 3L);
        assertEquals(Map.of(1, number, 2, name, 3, 3L), jdbc.calls().getFirst().parameters());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsMissingOrInvalidClassSelection(Long classId) {
        assertEquals("请选择有效的班级。",
                assertThrows(ServiceException.class, () -> service.create("S01", "王宁", classId)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void translatesClassDeletedSinceSelection() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1452));

        assertEquals("所选班级已不存在，请刷新班级列表后重新选择。",
                assertThrows(ServiceException.class, () -> service.update(7, "S01", "王宁", 3L)).getMessage());
    }

    @Test
    void translatesDuplicateStudentNumberOnInsertAndEdit() {
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));
        assertEquals("学号已存在，请使用其他学号。",
                assertThrows(ServiceException.class, () -> service.create("S01", "王宁", 3L)).getMessage());
        assertEquals("学号已存在，请使用其他学号。",
                assertThrows(ServiceException.class, () -> service.update(7, "S01", "王宁", 3L)).getMessage());
    }

    @Test
    void acceptsAnUnchangedEditEvenWhenJdbcCountsOnlyModifiedRows() throws Exception {
        jdbc.updateCount(0);
        jdbc.rows(List.of(Map.of()));

        service.update(7, " S01 ", " 王宁 ", 3L);
        assertEquals(List.of(
                new JdbcStub.Call("UPDATE student SET student_no = ?, full_name = ?, class_id = ? WHERE id = ?",
                        Map.of(1, "S01", 2, "王宁", 3, 3L, 4, 7L)),
                new JdbcStub.Call("SELECT 1 FROM student WHERE id = ?", Map.of(1, 7L))
        ), jdbc.calls());
    }

    @Test
    void explainsWhyReferencedStudentCannotBeDeleted() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));

        assertEquals("该学生已关联系统账号或成绩，无法删除。",
                assertThrows(ServiceException.class, () -> service.delete(7)).getMessage());
        assertEquals(1, jdbc.calls().size());
    }

    @Test
    void normalizesOptionalSearchTermsBeforeBinding() throws Exception {
        jdbc.rows(List.of());

        assertTrue(service.search("　", " 王% ", 3L).isEmpty());
        assertTrue(jdbc.calls().getFirst().sql().contains("WHERE s.full_name LIKE ? ESCAPE '!' AND s.class_id = ?"));
        assertEquals(Map.of(1, "%王!%%", 2, 3L), jdbc.calls().getFirst().parameters());
    }
}
