package edu.nuist.sms.service;

import edu.nuist.sms.dao.TeachingAssignmentDao;
import edu.nuist.sms.entity.TeachingAssignment;

import java.util.List;
import java.util.Map;

public final class TeachingAssignmentService {
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "同一教师、课程、班级和学期的授课安排已存在。",
            ServiceSupport.MISSING_PARENT, "所选教师、课程或班级已不存在，请重新打开编辑窗口并选择。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该授课安排已关联成绩，无法删除。");

    private final TeachingAssignmentDao dao;
    private final PermissionGuard permissions;

    TeachingAssignmentService(TeachingAssignmentDao dao, PermissionGuard permissions) {
        this.dao = dao;
        this.permissions = permissions;
    }

    public List<TeachingAssignment> search(Long teacherId, Long courseId, Long classId, String term)
            throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        validateFilter(teacherId, "教师");
        validateFilter(courseId, "课程");
        validateFilter(classId, "班级");
        return ServiceSupport.query(() -> dao.search(teacherId, courseId, classId, ServiceSupport.trim(term)));
    }

    public void create(Long teacherId, Long courseId, Long classId, String term) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        save(null, teacherId, courseId, classId, term);
    }

    public List<TeachingAssignment> ownAssignments() throws ServiceException {
        long teacherId = permissions.ownTeacherId(Permission.VIEW_OWN_ASSIGNMENTS);
        return ServiceSupport.query(() -> dao.search(teacherId, null, null, ""));
    }

    public void update(long id, Long teacherId, Long courseId, Long classId, String term) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "授课安排");
        save(id, teacherId, courseId, classId, term);
    }

    public void delete(long id) throws ServiceException {
        permissions.require(Permission.MANAGE_DATA);
        ServiceSupport.requireSelection(id, "授课安排");
        ServiceSupport.requireExisting(ServiceSupport.access(() -> dao.delete(id), DELETE_ERRORS), "授课安排");
    }

    private void save(Long id, Long teacherId, Long courseId, Long classId, String term) throws ServiceException {
        long teacher = requiredId(teacherId, "教师");
        long course = requiredId(courseId, "课程");
        long classInfo = requiredId(classId, "班级");
        String academicTerm = ServiceSupport.requiredText(term, "学期", 24);
        if (id == null) {
            ServiceSupport.access(() -> dao.insert(teacher, course, classInfo, academicTerm), SAVE_ERRORS);
        } else {
            ServiceSupport.requireExisting(
                    ServiceSupport.access(() -> dao.update(id, teacher, course, classInfo, academicTerm), SAVE_ERRORS),
                    "授课安排");
        }
    }

    private static long requiredId(Long id, String label) throws ServiceException {
        long value = id == null ? 0 : id;
        ServiceSupport.requireSelection(value, label);
        return value;
    }

    private static void validateFilter(Long id, String label) throws ServiceException {
        if (id != null) {
            ServiceSupport.requireSelection(id, label);
        }
    }
}
