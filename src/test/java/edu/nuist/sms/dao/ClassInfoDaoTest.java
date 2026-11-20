package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClassInfoDaoTest {
    @Test
    void searchesByEitherFieldAndEscapesLiteralWildcards() throws Exception {
        JdbcStub jdbc = new JdbcStub();
        jdbc.rows(List.of(Map.of("id", 3L, "class_no", "C_%!", "class_name", "软件一班")));

        assertEquals(List.of(new ClassInfo(3, "C_%!", "软件一班")), new ClassInfoDao(jdbc).search("_%!"));
        assertEquals(List.of(new JdbcStub.Call(
                "SELECT id, class_no, class_name FROM class_info"
                + " WHERE (class_no LIKE ? ESCAPE '!' OR class_name LIKE ? ESCAPE '!')"
                + " ORDER BY class_no, id", Map.of(1, "%!_!%!!%", 2, "%!_!%!!%"))), jdbc.calls());
        assertEquals(List.of("result set", "statement", "connection"), jdbc.closedResources());
    }

    @Test
    void closesStatementAndConnectionWhenDeleteFails() {
        JdbcStub jdbc = new JdbcStub();
        jdbc.failWith(new SQLException("foreign key", "23000", 1451));

        assertThrows(SQLException.class, () -> new ClassInfoDao(jdbc).delete(3));
        assertEquals(List.of(new JdbcStub.Call("DELETE FROM class_info WHERE id = ?", Map.of(1, 3L))),
                jdbc.calls());
        assertEquals(List.of("statement", "connection"), jdbc.closedResources());
    }
}
