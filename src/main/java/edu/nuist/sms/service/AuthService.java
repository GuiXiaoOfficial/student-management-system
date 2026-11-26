package edu.nuist.sms.service;

import edu.nuist.sms.dao.UserDao;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.util.PasswordHasher;

import java.util.Arrays;

public final class AuthService {
    private static final String LOGIN_FAILURE = "登录失败，请检查用户名和密码，或联系管理员。";
    private final UserDao users;
    private final SessionContext session;
    private final PermissionGuard permissions;

    AuthService(UserDao users, SessionContext session, PermissionGuard permissions) {
        this.users = users;
        this.session = session;
        this.permissions = permissions;
    }

    /** The supplied password buffer is consumed and cleared. */
    public synchronized User login(String username, char[] password) throws ServiceException {
        session.clear();
        try {
            String name = ServiceSupport.trim(username);
            UserDao.Credentials credentials = name.isEmpty() || name.codePointCount(0, name.length()) > 64
                    ? null : ServiceSupport.query(() -> users.findCredentials(name)).orElse(null);
            boolean matches = PasswordHasher.verify(password, credentials == null ? null : credentials.passwordHash());
            if (credentials == null || !matches || !credentials.user().enabled()) {
                throw new ServiceException(LOGIN_FAILURE);
            }
            User user = credentials.user();
            if (ServiceSupport.query(() -> users.findCredentials(name)).filter(credentials::equals).isEmpty()) {
                throw new ServiceException(LOGIN_FAILURE);
            }
            session.signIn(user);
            return user;
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    public void checkSession() throws ServiceException {
        permissions.requireSignedIn();
    }

    public synchronized void logout() {
        session.clear();
    }
}
