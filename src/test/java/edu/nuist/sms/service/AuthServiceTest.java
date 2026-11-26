package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.util.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.util.List;

import static edu.nuist.sms.service.TestAccounts.*;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    private static final String SECRET = "auth-fixture-password";
    private static final String HASH = PasswordHasher.hash(SECRET.toCharArray());
    private final JdbcStub jdbc = new JdbcStub();
    private final SmsServices services = new SmsServices(jdbc);

    @Test
    void authenticatesTeacherThenClearsSessionAndPasswordOnLogout() throws Exception {
        jdbc.rows(List.of(credentials(TEACHER, HASH)));
        jdbc.rows(List.of(credentials(TEACHER, HASH)));
        char[] password = SECRET.toCharArray();

        assertEquals(TEACHER, services.auth().login(" " + TEACHER.username() + " ", password));
        assertEquals(TEACHER, services.session().currentUser().orElseThrow());
        assertArrayEquals(new char[password.length], password);

        services.auth().logout();
        assertTrue(services.session().currentUser().isEmpty());
        assertThrows(ServiceException.class, services.assignments()::ownAssignments);
        assertEquals(2, jdbc.calls().size());
    }

    @Test
    void treatsWrongPasswordUnknownUserAndDisabledUserAsTheSameLoginFailure() {
        jdbc.rows(List.of(credentials(ADMIN, HASH)));
        jdbc.rows(List.of());
        jdbc.rows(List.of(credentials(disabled(ADMIN), HASH)));

        String incorrect = fail(ADMIN.username(), "wrong-password".toCharArray());
        assertEquals(incorrect, fail("missing-user", SECRET.toCharArray()));
        assertEquals(incorrect, fail(ADMIN.username(), SECRET.toCharArray()));
        assertTrue(services.session().currentUser().isEmpty());
    }

    @Test
    void rejectsChangeToCredentialsDuringAConcurrentLogin() {
        jdbc.rows(List.of(credentials(STUDENT, HASH)));
        jdbc.rows(List.of(credentials(disabled(STUDENT), HASH)));
        assertTrue(fail(STUDENT.username(), SECRET.toCharArray()).contains("登录失败"));
        assertTrue(services.session().currentUser().isEmpty());
    }

    private String fail(String username, char[] password) {
        try {
            return assertThrows(ServiceException.class, () -> services.auth().login(username, password)).getMessage();
        } finally {
            assertArrayEquals(new char[password.length], password);
        }
    }
}
