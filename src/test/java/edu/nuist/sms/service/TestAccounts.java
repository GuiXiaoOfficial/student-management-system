package edu.nuist.sms.service;

import edu.nuist.sms.dao.JdbcStub;
import edu.nuist.sms.dao.UserDao;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class TestAccounts {
    static final User ADMIN = new User(1, "test-admin", UserRole.ADMIN, null, null, true);
    static final User TEACHER = new User(2, "test-teacher", UserRole.TEACHER, null, 40L, true);
    static final User STUDENT = new User(3, "test-student", UserRole.STUDENT, 60L, null, true);

    private TestAccounts() {
    }

    static PermissionGuard adminGuard() {
        SessionContext session = new SessionContext();
        session.signIn(ADMIN);
        return new PermissionGuard(session, new UserDao(() -> {
            JdbcStub accounts = new JdbcStub();
            accounts.rows(List.of(row(ADMIN)));
            return accounts.open();
        }));
    }

    static Map<String, Object> row(User account) {
        Map<String, Object> data = new HashMap<>(Map.of("id", account.id(), "username", account.username(),
                "user_role", account.role().name(), "enabled", account.enabled()));
        data.put("teacher_id", account.teacherId());
        data.put("student_id", account.studentId());
        return data;
    }

    static Map<String, Object> credentials(User account, String hash) {
        Map<String, Object> row = row(account);
        row.put("password_hash", hash);
        return row;
    }

    static User disabled(User account) {
        return new User(account.id(), account.username(), account.role(), account.studentId(),
                account.teacherId(), false);
    }
}
