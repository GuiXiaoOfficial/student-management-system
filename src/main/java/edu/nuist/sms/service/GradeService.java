package edu.nuist.sms.service;

import edu.nuist.sms.dao.GradeDao;
import edu.nuist.sms.dao.TeachingAssignmentDao;
import edu.nuist.sms.entity.Grade;
import edu.nuist.sms.entity.GradeFilter;
import edu.nuist.sms.entity.GradeStatistics;
import edu.nuist.sms.entity.Student;
import edu.nuist.sms.entity.TeachingAssignment;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class GradeService {
    private static final Pattern SCORE = Pattern.compile("-?[0-9]{1,3}(\\.[0-9]{1,2})?");
    private static final BigDecimal MAX_SCORE = BigDecimal.valueOf(100);
    private static final Map<Integer, String> SAVE_ERRORS = Map.of(
            ServiceSupport.DUPLICATE_KEY, "该学生在此授课安排下已有成绩，请查询后修改。",
            ServiceSupport.MISSING_PARENT, "学生或授课安排已变更，请刷新后重新选择。");
    private static final Map<Integer, String> DELETE_ERRORS = Map.of(
            ServiceSupport.REFERENCED_ROW, "该成绩存在关联记录，数据库拒绝删除。");
    private final GradeDao grades;
    private final TeachingAssignmentDao assignments;
    private final PermissionGuard permissions;

    GradeService(GradeDao grades, TeachingAssignmentDao assignments, PermissionGuard permissions) {
        this.grades = grades;
        this.assignments = assignments;
        this.permissions = permissions;
    }

    public List<Grade> search(GradeFilter filter) throws ServiceException {
        return query(filter, false);
    }

    public GradeStatistics statistics(GradeFilter filter) throws ServiceException {
        return GradeStatisticsCalculator.calculate(query(filter, true));
    }

    public List<TeachingAssignment> availableAssignments() throws ServiceException {
        Long owner = teacherScope(permissions.require(Permission.WRITE_GRADES));
        return ServiceSupport.query(() -> assignments.search(owner, null, null, ""));
    }

    public List<Student> eligibleStudents(long assignmentId) throws ServiceException {
        Long owner = teacherScope(permissions.require(Permission.WRITE_GRADES));
        ServiceSupport.requireSelection(assignmentId, "授课安排");
        return ServiceSupport.query(() -> grades.eligibleStudents(assignmentId, owner));
    }

    public void create(long assignmentId, long studentId, String value) throws ServiceException {
        Long owner = teacherScope(permissions.require(Permission.WRITE_GRADES));
        ServiceSupport.requireSelection(assignmentId, "授课安排");
        ServiceSupport.requireSelection(studentId, "学生");
        BigDecimal score = parse(value, "成绩");
        if (!ServiceSupport.access(() -> grades.insert(assignmentId, studentId, score, owner), SAVE_ERRORS)) {
            throw new ServiceException("无法录入。请确认学生属于该授课班级，且授课安排存在并在权限范围内。");
        }
    }

    public void updateScore(long id, String value) throws ServiceException {
        Long owner = teacherScope(permissions.require(Permission.WRITE_GRADES));
        ServiceSupport.requireSelection(id, "成绩");
        BigDecimal score = parse(value, "成绩");
        if (!ServiceSupport.access(() -> grades.updateScore(id, score, owner), SAVE_ERRORS)) {
            throw new ServiceException("该成绩不存在或超出权限范围，请刷新列表。");
        }
    }

    public void delete(long id) throws ServiceException {
        permissions.require(Permission.DELETE_GRADES);
        ServiceSupport.requireSelection(id, "成绩");
        ServiceSupport.requireExisting(ServiceSupport.access(() -> grades.delete(id), DELETE_ERRORS), "成绩");
    }

    private List<Grade> query(GradeFilter entered, boolean exactStudentNo) throws ServiceException {
        User user = permissions.require(Permission.VIEW_GRADES);
        Long teacherId = teacherScope(user);
        Long studentId = user.role() == UserRole.STUDENT ? PermissionGuard.requireLinkedId(user.studentId()) : null;
        GradeFilter filter = entered == null ? GradeFilter.ALL : entered;
        BigDecimal min = optionalScore(filter.minimum(), "最低分");
        BigDecimal max = optionalScore(filter.maximum(), "最高分");
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new ServiceException("最低分不能高于最高分。");
        }
        GradeFilter text = new GradeFilter(ServiceSupport.trim(filter.studentNo()),
                ServiceSupport.trim(filter.studentName()), ServiceSupport.trim(filter.classNo()),
                ServiceSupport.trim(filter.courseNo()), ServiceSupport.trim(filter.teacherNo()),
                ServiceSupport.trim(filter.term()), "", "");
        return ServiceSupport.query(() -> grades.search(text, min, max, teacherId, studentId, exactStudentNo));
    }

    private static Long teacherScope(User user) throws ServiceException {
        return user.role() == UserRole.TEACHER ? PermissionGuard.requireLinkedId(user.teacherId()) : null;
    }

    private static BigDecimal optionalScore(String value, String label) throws ServiceException {
        return ServiceSupport.trim(value).isEmpty() ? null : parse(value, label);
    }

    private static BigDecimal parse(String value, String label) throws ServiceException {
        String text = ServiceSupport.trim(value);
        if (!SCORE.matcher(text).matches()) {
            throw new ServiceException(label + "须填写数字，最多保留两位小数。");
        }
        BigDecimal score = new BigDecimal(text);
        if (score.signum() < 0 || score.compareTo(MAX_SCORE) > 0) {
            throw new ServiceException(label + "须在 0 到 100 之间。");
        }
        return score.setScale(2);
    }
}
