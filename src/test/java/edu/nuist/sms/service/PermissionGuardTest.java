package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static edu.nuist.sms.service.TestAccounts.*;
import static org.junit.jupiter.api.Assertions.*;

class PermissionGuardTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final SmsServices services = new SmsServices(jdbc);

    @Test
    void refusesDirectServiceCallsBeforeAuthentication() {
        assertThrows(ServiceException.class, () -> services.classes().search(""));
        assertThrows(ServiceException.class, () -> services.students().search("", "", null));
        assertThrows(ServiceException.class, () -> services.teachers().search("", ""));
        assertThrows(ServiceException.class, () -> services.courses().search("", ""));
        assertThrows(ServiceException.class, () -> services.assignments().search(null, null, null, ""));
        assertThrows(ServiceException.class, () -> services.users().search(""));
        assertEquals(0, jdbc.openCount());
    }

    @Test
    void allowsAdministratorToCallExistingManagementServicesAndListAccounts() throws Exception {
        services.session().signIn(ADMIN);
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.rows(List.of(Map.of("id", 1L, "class_no", "B01", "class_name", "一班")));
        jdbc.rows(List.of(row(ADMIN)));
        jdbc.rows(List.of(row(STUDENT)));

        assertEquals("B01", services.classes().search("").getFirst().classNo());
        assertEquals(STUDENT, services.users().search("").getFirst());
        assertFalse(jdbc.calls().getLast().sql().contains("password_hash"));
    }

    @Test
    void teacherCanReadOwnProfileAndAssignmentsButCannotSetSomeoneElsesFilterOrAdminister() throws Exception {
        services.session().signIn(TEACHER);
        jdbc.rows(List.of(row(TEACHER)));
        jdbc.rows(List.of(Map.of("id", 40L, "teacher_no", "T40", "full_name", "教师甲")));
        jdbc.rows(List.of(row(TEACHER)));
        jdbc.rows(List.of());
        for (int i = 0; i < 4; i++) {
            jdbc.rows(List.of(row(TEACHER)));
        }

        assertEquals(40, services.teachers().ownProfile().id());
        assertTrue(services.assignments().ownAssignments().isEmpty());
        assertEquals(Map.of(1, 40L), jdbc.calls().get(1).parameters());
        assertTrue(jdbc.calls().get(3).sql().contains("WHERE a.teacher_id = ?"));
        assertEquals(Map.of(1, 40L), jdbc.calls().get(3).parameters());
        assertThrows(ServiceException.class, () -> services.assignments().search(41L, null, null, ""));
        assertThrows(ServiceException.class, () -> services.teachers().update(41L, "T41", "教师乙"));
        assertThrows(ServiceException.class, () -> services.students().search("", "", null));
        assertThrows(ServiceException.class, () -> services.users().update(TEACHER.id(), "teacher", null, null, null));
        assertEquals(8, jdbc.calls().size());
    }

    @Test
    void studentQueryBindsOnlyTheLinkedIdAndRejectsQueriesForOtherStudents() throws Exception {
        services.session().signIn(STUDENT);
        jdbc.rows(List.of(row(STUDENT)));
        jdbc.rows(List.of(Map.of("id", 60L, "student_no", "S60", "full_name", "学生甲",
                "class_id", 10L, "class_no", "B10", "class_name", "一班")));
        for (int i = 0; i < 3; i++) {
            jdbc.rows(List.of(row(STUDENT)));
        }

        assertEquals("S60", services.students().ownProfile().studentNo());
        assertTrue(jdbc.calls().get(1).sql().contains("WHERE s.id = ?"));
        assertEquals(Map.of(1, 60L), jdbc.calls().get(1).parameters());
        assertThrows(ServiceException.class, () -> services.students().search("S61", "", null));
        assertThrows(ServiceException.class, () -> services.students().delete(61));
        assertThrows(ServiceException.class, services.teachers()::ownProfile);
        assertEquals(5, jdbc.calls().size());
    }

    @Test
    void revokesSessionWhenTheAccountHasBeenDisabled() {
        services.session().signIn(STUDENT);
        jdbc.rows(List.of(row(disabled(STUDENT))));

        assertThrows(ServiceException.class, services.students()::ownProfile);
        assertTrue(services.session().currentUser().isEmpty());
        assertEquals(1, jdbc.calls().size());
    }
}
