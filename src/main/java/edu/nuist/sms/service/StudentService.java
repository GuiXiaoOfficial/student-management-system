package edu.nuist.sms.service;

import edu.nuist.sms.dao.StudentDao;
import edu.nuist.sms.entity.Student;

import java.util.List;
import java.util.Map;

public final class StudentService {
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "学号已存在，请使用其他学号。",
            ServiceSupport.MISSING_PARENT, "所选班级已不存在，请刷新班级列表后重新选择。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该学生已关联系统账号或成绩，无法删除。");

    private final StudentDao dao;
    private final PermissionGuard permissions;

    StudentService(StudentDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    public List<Student> search(String studentNo, String fullName, Long classId) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        if (classId != null) {
            ServiceSupport.requireSelection(classId, "班级");
        }
        return ServiceSupport.query(() -> dao.search(
                ServiceSupport.trim(studentNo), ServiceSupport.trim(fullName), classId));
    }

    public void create(String studentNo, String fullName, Long classId) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        String number = ServiceSupport.requiredText(studentNo, "学号", 32);
        String name = ServiceSupport.requiredText(fullName, "姓名", 80);
        long selectedClass = requiredClass(classId);
        ServiceSupport.access(() -> dao.insert(number, name, selectedClass), SAVE_ERRORS);
    }

    public Student ownProfile() throws ServiceException {
        long id = permissions.ownStudentId();
        return ServiceSupport.query(() -> dao.findById(id))
                .orElseThrow(() -> new ServiceException("关联的学生档案已不存在，请联系管理员。"));
    }

    public void update(long id, String studentNo, String fullName, Long classId) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "学生");
        String number = ServiceSupport.requiredText(studentNo, "学号", 32);
        String name = ServiceSupport.requiredText(fullName, "姓名", 80);
        long selectedClass = requiredClass(classId);
        requireExisting(ServiceSupport.access(() -> dao.update(id, number, name, selectedClass), SAVE_ERRORS));
    }

    public void delete(long id) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "学生");
        requireExisting(ServiceSupport.access(() -> dao.delete(id), DELETE_ERRORS));
    }

    private static long requiredClass(Long classId) throws ServiceException {
        if (classId == null || classId <= 0) {
            throw new ServiceException("请选择有效的班级。");
        }
        return classId;
    }

    private static void requireExisting(boolean exists) throws ServiceException {
        if (!exists) {
            throw new ServiceException("该学生已不存在，请刷新列表。");
        }
    }
}
