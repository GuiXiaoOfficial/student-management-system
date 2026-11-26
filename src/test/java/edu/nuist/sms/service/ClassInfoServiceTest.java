package edu.nuist.sms.service;

import edu.nuist.sms.dao.ClassInfoDao;
import edu.nuist.sms.dao.JdbcStub;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassInfoServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final ClassInfoService service = new ClassInfoService(new ClassInfoDao(jdbc), TestAccounts.adminGuard());

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \t　 "})
    void rejectsBlankClassFieldsBeforeOpeningConnection(String blank) {
        assertEquals("班级编号不能为空。",
                assertThrows(ServiceException.class, () -> service.create(blank, "软件一班")).getMessage());
        assertEquals("班级名称不能为空。",
                assertThrows(ServiceException.class, () -> service.update(1, "C01", blank)).getMessage());
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void acceptsInclusiveCharacterLimitsAndTrimsInput() throws Exception {
        String number = "0".repeat(32);
        String name = "𠮷".repeat(100);
        jdbc.updateCount(1);

        service.create(" " + number + " ", " " + name + " ");
        assertEquals(Map.of(1, number, 2, name), jdbc.calls().getFirst().parameters());
    }

    @Test
    void rejectsOversizedNumberAndName() {
        assertTrue(assertThrows(ServiceException.class, () -> service.create("A".repeat(33), "一班"))
                .getMessage().contains("32"));
        assertTrue(assertThrows(ServiceException.class, () -> service.create("C01", "班".repeat(101)))
                .getMessage().contains("100"));
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void translatesDuplicateClassNumber() {
        jdbc.failWith(new SQLException("duplicate", "23000", 1062));

        assertEquals("班级编号已存在，请使用其他编号。",
                assertThrows(ServiceException.class, () -> service.create("C01", "软件一班")).getMessage());
    }

    @Test
    void explainsWhyReferencedClassCannotBeDeleted() {
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));

        assertEquals("该班级已关联学生或授课安排，无法删除。",
                assertThrows(ServiceException.class, () -> service.delete(3)).getMessage());
        assertEquals(1, jdbc.calls().size());
    }

    @Test
    void handlesMissingRowOnDelete() {
        jdbc.updateCount(0);

        assertEquals("该班级已不存在，请刷新列表。",
                assertThrows(ServiceException.class, () -> service.delete(3)).getMessage());
    }

    @Test
    void keepsConnectionAndConfigurationErrorsFriendly() {
        ClassInfoService offline = new ClassInfoService(new ClassInfoDao(() -> {
            throw new SQLException("driver details", "08S01");
        }), TestAccounts.adminGuard());
        ClassInfoService badConfig = new ClassInfoService(new ClassInfoDao(() -> {
            throw new IOException("file details");
        }), TestAccounts.adminGuard());

        String connectionMessage = assertThrows(ServiceException.class, () -> offline.search("")).getMessage();
        String configMessage = assertThrows(ServiceException.class, () -> badConfig.search("")).getMessage();
        assertTrue(connectionMessage.contains("无法连接数据库"));
        assertTrue(configMessage.contains("db.properties"));
        assertFalse(connectionMessage.contains("driver details"));
        assertFalse(configMessage.contains("file details"));
    }
}
