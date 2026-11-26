package edu.nuist.sms.service;

import edu.nuist.sms.dao.ClassInfoDao;
import edu.nuist.sms.entity.ClassInfo;

import java.util.List;
import java.util.Map;

public final class ClassInfoService {
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "班级编号已存在，请使用其他编号。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该班级已关联学生或授课安排，无法删除。");

    private final ClassInfoDao dao;
    private final PermissionGuard permissions;

    ClassInfoService(ClassInfoDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    public List<ClassInfo> search(String keyword) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        return ServiceSupport.query(() -> dao.search(ServiceSupport.trim(keyword)));
    }

    public void create(String classNo, String className) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        String number = ServiceSupport.requiredText(classNo, "班级编号", 32);
        String name = ServiceSupport.requiredText(className, "班级名称", 100);
        ServiceSupport.access(() -> dao.insert(number, name), SAVE_ERRORS);
    }

    public void update(long id, String classNo, String className) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "班级");
        String number = ServiceSupport.requiredText(classNo, "班级编号", 32);
        String name = ServiceSupport.requiredText(className, "班级名称", 100);
        requireExisting(ServiceSupport.access(() -> dao.update(id, number, name), SAVE_ERRORS));
    }

    public void delete(long id) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "班级");
        requireExisting(ServiceSupport.access(() -> dao.delete(id), DELETE_ERRORS));
    }

    private static void requireExisting(boolean exists) throws ServiceException {
        if (!exists) {
            throw new ServiceException("该班级已不存在，请刷新列表。");
        }
    }
}
