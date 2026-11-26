package edu.nuist.sms.service;

import edu.nuist.sms.dao.UserDao;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;
import edu.nuist.sms.util.PasswordHasher;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class UserService {
    private static final Map<Integer, String> WRITE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "用户名已存在，或所选档案已绑定其他账号。",
            ServiceSupport.MISSING_PARENT, "所选教师或学生档案已不存在，请刷新后重新选择。");
    private final UserDao dao;
    private final PermissionGuard permissions;

    UserService(UserDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    public List<User> search(String username) throws ServiceException {
        permissions.require(Permission.MANAGE_USERS);
        return ServiceSupport.query(() -> dao.search(ServiceSupport.trim(username)));
    }

    /** The supplied password buffer is consumed and cleared. */
    public void create(String username, UserRole role, Long studentId, Long teacherId, char[] password)
            throws ServiceException {
        try {
            User actor = permissions.require(Permission.MANAGE_USERS);
            String name = ServiceSupport.requiredText(username, "用户名", 64);
            validateIdentity(role, studentId, teacherId);
            String hash = hash(password);
            asAdmin(actor, (connection, locked) -> dao.insert(connection, name, hash, role, studentId, teacherId));
        } finally {
            erase(password);
        }
    }

    public void update(long id, String username, UserRole role, Long studentId, Long teacherId)
            throws ServiceException {
        User actor = permissions.require(Permission.MANAGE_USERS);
        String name = ServiceSupport.requiredText(username, "用户名", 64);
        validateIdentity(role, studentId, teacherId);
        asAdmin(actor, (connection, locked) -> {
            User target = target(locked, id);
            protectLastAdmin(locked, target, role == UserRole.ADMIN && target.enabled());
            dao.update(connection, id, name, role, studentId, teacherId);
        });
    }

    /** The supplied password buffer is consumed and cleared. */
    public void resetPassword(long id, char[] password) throws ServiceException {
        try {
            User actor = permissions.require(Permission.MANAGE_USERS);
            String hash = hash(password);
            asAdmin(actor, (connection, locked) -> {
                target(locked, id);
                dao.resetPassword(connection, id, hash);
            });
        } finally {
            erase(password);
        }
    }

    public void setEnabled(long id, boolean enabled) throws ServiceException {
        User actor = permissions.require(Permission.MANAGE_USERS);
        asAdmin(actor, (connection, locked) -> {
            User target = target(locked, id);
            protectLastAdmin(locked, target, enabled && target.role() == UserRole.ADMIN);
            dao.setEnabled(connection, id, enabled);
        });
    }

    public void delete(long id) throws ServiceException {
        User actor = permissions.require(Permission.MANAGE_USERS);
        asAdmin(actor, (connection, locked) -> {
            protectLastAdmin(locked, target(locked, id), false);
            dao.delete(connection, id);
        });
    }

    void bootstrap(String username, char[] password) throws ServiceException {
        try {
            String name = ServiceSupport.requiredText(username, "用户名", 64);
            String hash = hash(password);
            transaction((connection, locked) -> {
                if (locked.stream().anyMatch(user -> user.role() == UserRole.ADMIN)) {
                    throw new ServiceException("数据库已有管理员账号，请使用登录入口。");
                }
                dao.insert(connection, name, hash, UserRole.ADMIN, null, null);
            });
        } finally {
            erase(password);
        }
    }

    private void asAdmin(User actor, AccountChange change) throws ServiceException {
        transaction((connection, locked) -> {
            User current = locked.stream().filter(user -> user.id() == actor.id()).findFirst().orElse(null);
            permissions.validate(actor, current);
            change.apply(connection, locked);
        });
    }

    private void transaction(AccountChange change) throws ServiceException {
        ServiceSupport.access(() -> {
            try (Connection connection = dao.open()) {
                connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                connection.setAutoCommit(false);
                try {
                    change.apply(connection, dao.lockAccounts(connection));
                    connection.commit();
                } catch (SQLException | ServiceException | RuntimeException exception) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackError) {
                        exception.addSuppressed(rollbackError);
                    }
                    throw exception;
                }
            }
            return null;
        }, WRITE_ERRORS);
    }

    private static void validateIdentity(UserRole role, Long studentId, Long teacherId) throws ServiceException {
        if (role == null) {
            throw new ServiceException("请选择账号角色。");
        }
        boolean valid = switch (role) {
            case ADMIN -> studentId == null && teacherId == null;
            case TEACHER -> studentId == null && teacherId != null && teacherId > 0;
            case STUDENT -> teacherId == null && studentId != null && studentId > 0;
        };
        if (!valid) {
            throw new ServiceException(switch (role) {
                case ADMIN -> "管理员账号无需关联教师或学生档案，请清空关联项。";
                case TEACHER -> "教师账号必须关联一个有效教师档案。";
                case STUDENT -> "学生账号必须关联一个有效学生档案。";
            });
        }
    }

    private static User target(List<User> accounts, long id) throws ServiceException {
        return accounts.stream().filter(user -> user.id() == id).findFirst()
                .orElseThrow(() -> new ServiceException("该账号已不存在，请刷新列表。"));
    }

    private static void protectLastAdmin(List<User> accounts, User target, boolean remainsActiveAdmin)
            throws ServiceException {
        if (target.enabled() && target.role() == UserRole.ADMIN && !remainsActiveAdmin
                && accounts.stream().noneMatch(user -> user.id() != target.id()
                        && user.enabled() && user.role() == UserRole.ADMIN)) {
            throw new ServiceException("系统至少需要一个启用的管理员，不能停用、删除或变更最后一个管理员的角色。");
        }
    }

    private static String hash(char[] password) throws ServiceException {
        try {
            return PasswordHasher.hash(password);
        } catch (IllegalArgumentException exception) {
            throw new ServiceException(PasswordHasher.POLICY, exception);
        }
    }

    private static void erase(char[] password) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }

    @FunctionalInterface
    private interface AccountChange {
        void apply(Connection connection, List<User> accounts) throws SQLException, ServiceException;
    }
}
