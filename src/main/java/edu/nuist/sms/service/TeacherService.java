package edu.nuist.sms.service;

import edu.nuist.sms.dao.TeacherDao;
import edu.nuist.sms.entity.Teacher;

import java.util.List;
import java.util.Map;

public final class TeacherService implements NumberedEntryService<Teacher> {
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "教师编号已存在，请使用其他编号。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该教师已关联授课安排或系统账号，无法删除。");

    private final TeacherDao dao;
    private final PermissionGuard permissions;

    TeacherService(TeacherDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    @Override
    public List<Teacher> search(String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        return ServiceSupport.query(() -> dao.search(ServiceSupport.trim(number), ServiceSupport.trim(name)));
    }

    public Teacher ownProfile() throws ServiceException {
        long id = permissions.ownTeacherId(Permission.VIEW_OWN_TEACHER);
        return ServiceSupport.query(() -> dao.findById(id))
                .orElseThrow(() -> new ServiceException("关联的教师档案已不存在，请联系管理员。"));
    }

    @Override
    public void create(String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        String validNumber = ServiceSupport.requiredText(number, "教师编号", 32);
        String validName = ServiceSupport.requiredText(name, "姓名", 80);
        ServiceSupport.access(() -> dao.insert(validNumber, validName), SAVE_ERRORS);
    }

    @Override
    public void update(long id, String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "教师");
        String validNumber = ServiceSupport.requiredText(number, "教师编号", 32);
        String validName = ServiceSupport.requiredText(name, "姓名", 80);
        ServiceSupport.requireExisting(ServiceSupport.access(() -> dao.update(id, validNumber, validName),
                SAVE_ERRORS), "教师");
    }

    @Override
    public void delete(long id) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "教师");
        ServiceSupport.requireExisting(ServiceSupport.access(() -> dao.delete(id), DELETE_ERRORS), "教师");
    }
}
