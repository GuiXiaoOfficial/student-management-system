package edu.nuist.sms.service;

import edu.nuist.sms.dao.CourseDao;
import edu.nuist.sms.entity.Course;

import java.util.List;
import java.util.Map;

public final class CourseService implements NumberedEntryService<Course> {
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "课程编号已存在，请使用其他编号。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该课程已关联授课安排，无法删除。");

    private final CourseDao dao;
    private final PermissionGuard permissions;

    CourseService(CourseDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    @Override
    public List<Course> search(String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        return ServiceSupport.query(() -> dao.search(ServiceSupport.trim(number), ServiceSupport.trim(name)));
    }

    @Override
    public void create(String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        String validNumber = ServiceSupport.requiredText(number, "课程编号", 32);
        String validName = ServiceSupport.requiredText(name, "课程名称", 100);
        ServiceSupport.access(() -> dao.insert(validNumber, validName), SAVE_ERRORS);
    }

    @Override
    public void update(long id, String number, String name) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "课程");
        String validNumber = ServiceSupport.requiredText(number, "课程编号", 32);
        String validName = ServiceSupport.requiredText(name, "课程名称", 100);
        ServiceSupport.requireExisting(ServiceSupport.access(() -> dao.update(id, validNumber, validName),
                SAVE_ERRORS), "课程");
    }

    @Override
    public void delete(long id) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "课程");
        ServiceSupport.requireExisting(ServiceSupport.access(() -> dao.delete(id), DELETE_ERRORS), "课程");
    }
}
