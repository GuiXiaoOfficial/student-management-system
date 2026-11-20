package edu.nuist.sms.dao;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Student;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentDaoTest {
    private static final String SELECT = "SELECT s.id, s.student_no, s.full_name, s.class_id, c.class_no, c.class_name"
            + " FROM student s JOIN class_info c ON c.id = s.class_id";
    private static final String ORDER = " ORDER BY s.student_no, s.id";

    @Test
    void combinesSearchFiltersAndMapsClassAndStudent() throws Exception {
        JdbcStub jdbc = new JdbcStub();
        jdbc.rows(List.of(Map.of("id", 7L, "student_no", "A%23", "full_name", "王_宁",
                "class_id", 3L, "class_no", "C01", "class_name", "软件一班")));

        assertEquals(List.of(new Student(7, "A%23", "王_宁", new ClassInfo(3, "C01", "软件一班"))),
                new StudentDao(jdbc).search("A%", "王_", 3L));
        assertEquals(List.of(new JdbcStub.Call(SELECT
                + " WHERE s.student_no LIKE ? ESCAPE '!' AND s.full_name LIKE ? ESCAPE '!' AND s.class_id = ?"
                + ORDER, Map.of(1, "%A!%%", 2, "%王!_%", 3, 3L))), jdbc.calls());
        assertEquals(List.of("result set", "statement", "connection"), jdbc.closedResources());
    }

    @Test
    void classOnlyFilterBindsTheFirstParameter() throws Exception {
        JdbcStub jdbc = new JdbcStub();
        jdbc.rows(List.of());

        assertTrue(new StudentDao(jdbc).search("", "", 3L).isEmpty());
        assertEquals(List.of(new JdbcStub.Call(SELECT + " WHERE s.class_id = ?" + ORDER, Map.of(1, 3L))),
                jdbc.calls());
    }

    @Test
    void emptySearchListsAllStudents() throws Exception {
        JdbcStub jdbc = new JdbcStub();
        jdbc.rows(List.of());

        assertTrue(new StudentDao(jdbc).search("", "", null).isEmpty());
        assertEquals(List.of(new JdbcStub.Call(SELECT + ORDER, Map.of())), jdbc.calls());
    }
}
