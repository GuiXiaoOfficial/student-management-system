package edu.nuist.sms.service;

import edu.nuist.sms.dao.UserDao;
import edu.nuist.sms.entity.User;

final class PermissionGuard {
    private final SessionContext session;
    private final UserDao users;

    PermissionGuard(SessionContext session, UserDao users) {
        this.session = session;
        this.users = users;
    }

    User require(Permission permission) throws ServiceException {
        User current = requireSignedIn();
        if (!permission.allows(current.role())) {
            throw new ServiceException("当前角色没有执行此操作的权限。");
        }
        return current;
    }

    long ownTeacherId(Permission permission) throws ServiceException {
        return requireLinkedId(require(permission).teacherId());
    }

    long ownStudentId() throws ServiceException {
        return requireLinkedId(require(Permission.VIEW_OWN_STUDENT).studentId());
    }

    static long requireLinkedId(Long id) throws ServiceException {
        if (id == null || id <= 0) {
            throw new ServiceException("账号缺少有效的档案关联，请联系管理员。");
        }
        return id;
    }

    User requireSignedIn() throws ServiceException {
        User current = session.currentUser().orElseThrow(() -> new ServiceException("请先登录。"));
        User saved = ServiceSupport.query(() -> users.findById(current.id())).orElse(null);
        validate(current, saved);
        return current;
    }

    void validate(User current, User saved) throws ServiceException {
        if (!current.enabled() || !current.equals(saved)) {
            session.revoke(current);
            throw new ServiceException("账号状态或身份已变更，请重新登录。");
        }
        if (session.currentUser().orElse(null) != current) {
            throw new ServiceException("请先登录。");
        }
    }
}
