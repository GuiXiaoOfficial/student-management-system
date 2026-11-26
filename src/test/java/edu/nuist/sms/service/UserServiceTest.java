package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;
import edu.nuist.sms.util.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static edu.nuist.sms.service.TestAccounts.*;
import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    private final JdbcStub jdbc = new JdbcStub();
    private final SmsServices services = new SmsServices(jdbc);

    @Test
    void convertsDuplicateUsernameAndOneAccountPerProfileConstraints() {
        services.session().signIn(ADMIN);
        lock(ADMIN);
        jdbc.failWith(new SQLException("uq_user_username", "23000", 1062));
        lock(ADMIN, TEACHER);
        jdbc.failWith(new SQLException("uq_user_teacher", "23000", 1062));

        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().create(ADMIN.username(), UserRole.ADMIN, null, null, password()))
                .getMessage().contains("用户名已存在"));
        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().update(TEACHER.id(), TEACHER.username(), UserRole.TEACHER, null, 41L))
                .getMessage().contains("档案已绑定"));
        assertEquals(2, jdbc.transactions().stream().filter("rollback"::equals).count());
    }

    @Test
    void rejectsMissingAndIncompatibleRoleAssociations() {
        services.session().signIn(ADMIN);
        for (int i = 0; i < 4; i++) {
            checkActor();
        }

        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().create("teacher", UserRole.TEACHER, null, null, password()))
                .getMessage().contains("有效教师档案"));
        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().create("student", UserRole.STUDENT, 0L, null, password()))
                .getMessage().contains("有效学生档案"));
        assertThrows(ServiceException.class,
                () -> services.users().create("admin", UserRole.ADMIN, 1L, null, password()));
        assertThrows(ServiceException.class,
                () -> services.users().create("undefined", null, null, null, password()));
        assertTrue(jdbc.transactions().isEmpty());
    }

    @Test
    void convertsRemovedTeacherAndStudentForeignKeys() {
        services.session().signIn(ADMIN);
        lock(ADMIN, TEACHER);
        jdbc.failWith(new SQLException("fk_user_teacher", "23000", 1452));
        lock(ADMIN, STUDENT);
        jdbc.failWith(new SQLException("fk_user_student", "23000", 1452));

        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().update(TEACHER.id(), TEACHER.username(), UserRole.TEACHER, null, 400L))
                .getMessage().contains("档案已不存在"));
        assertTrue(assertThrows(ServiceException.class,
                () -> services.users().update(STUDENT.id(), STUDENT.username(), UserRole.STUDENT, 600L, null))
                .getMessage().contains("档案已不存在"));
    }

    @Test
    void assignsRoleUsingOnlyTheCorrectForeignKeyAndStoresOnlyTheBcryptHash() throws Exception {
        services.session().signIn(ADMIN);
        lock(ADMIN);
        jdbc.updateCount(1);
        char[] secret = password();
        services.users().create("教师账号", UserRole.TEACHER, null, 40L, secret);

        var bindings = jdbc.calls().getLast().parameters();
        assertEquals("TEACHER", bindings.get(3));
        assertNull(bindings.get(4));
        assertEquals(40L, bindings.get(5));
        assertTrue(PasswordHasher.verify(password(), (String) bindings.get(2)));
        assertArrayEquals(new char[secret.length], secret);
        assertEquals(List.of("setTransactionIsolation", "setAutoCommit", "commit"), jdbc.transactions());
    }

    @Test
    void resetsPasswordWithoutReturningOrReadingTheOldHash() throws Exception {
        services.session().signIn(ADMIN);
        lock(ADMIN, STUDENT);
        jdbc.updateCount(1);
        services.users().resetPassword(STUDENT.id(), password());

        assertTrue(jdbc.calls().getLast().sql().startsWith("UPDATE sys_user SET password_hash = ?"));
        assertTrue(jdbc.calls().stream().noneMatch(call -> call.sql().startsWith("SELECT")
                && call.sql().contains("password_hash")));
        assertEquals(STUDENT.id(), jdbc.calls().getLast().parameters().get(2));
    }

    @Test
    void protectsTheOnlyEnabledAdminAgainstDisableDeleteAndRoleChange() {
        services.session().signIn(ADMIN);
        User disabledAdmin = new User(4, "disabled", UserRole.ADMIN, null, null, false);
        for (int i = 0; i < 3; i++) {
            lock(ADMIN, disabledAdmin);
        }

        assertTrue(assertThrows(ServiceException.class, () -> services.users().setEnabled(ADMIN.id(), false))
                .getMessage().contains("最后一个管理员"));
        assertThrows(ServiceException.class, () -> services.users().delete(ADMIN.id()));
        assertThrows(ServiceException.class,
                () -> services.users().update(ADMIN.id(), ADMIN.username(), UserRole.TEACHER, null, 40L));
        assertEquals(3, jdbc.calls().stream().filter(call -> call.sql().endsWith("FOR UPDATE")).count());
        assertEquals(3, jdbc.transactions().stream().filter("rollback"::equals).count());
        assertTrue(jdbc.calls().stream().allMatch(call -> call.sql().startsWith("SELECT")));
    }

    @Test
    void enablesAndDisablesAccountsWhenAnActiveAdministratorRemains() throws Exception {
        services.session().signIn(ADMIN);
        User second = new User(4, "second", UserRole.ADMIN, null, null, true);
        lock(ADMIN, second);
        jdbc.updateCount(1);
        lock(ADMIN, disabled(second));
        jdbc.updateCount(1);

        services.users().setEnabled(second.id(), false);
        services.users().setEnabled(second.id(), true);
        assertEquals(false, jdbc.calls().get(2).parameters().get(1));
        assertEquals(true, jdbc.calls().get(5).parameters().get(1));
    }

    @Test
    void rechecksAdminInsideTheWriteTransaction() {
        services.session().signIn(ADMIN);
        lock(disabled(ADMIN), STUDENT);

        assertThrows(ServiceException.class, () -> services.users().delete(STUDENT.id()));
        assertTrue(services.session().currentUser().isEmpty());
        assertEquals(List.of("setTransactionIsolation", "setAutoCommit", "rollback"), jdbc.transactions());
        assertEquals(2, jdbc.calls().size());
    }

    @Test
    void bootstrapRequiresAnExplicitPasswordAndRefusesAnExistingAdministrator() throws Exception {
        jdbc.rows(List.of());
        jdbc.updateCount(1);
        services.users().bootstrap("operator-created", password());
        jdbc.rows(List.of(row(ADMIN)));

        assertEquals("ADMIN", jdbc.calls().get(1).parameters().get(3));
        assertThrows(ServiceException.class, () -> services.users().bootstrap("another", password()));
        assertEquals(3, jdbc.calls().size());
        assertTrue(services.session().currentUser().isEmpty());
    }

    private void checkActor() {
        jdbc.rows(List.of(row(ADMIN)));
    }

    private void lock(User... accounts) {
        checkActor();
        jdbc.rows(java.util.Arrays.stream(accounts).map(TestAccounts::row).toList());
    }

    private char[] password() {
        return "unit-test-secret-phrase".toCharArray();
    }
}
