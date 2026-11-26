package edu.nuist.sms.service;

import edu.nuist.sms.config.DatabaseConnection;
import edu.nuist.sms.dao.ClassInfoDao;
import edu.nuist.sms.dao.ConnectionProvider;
import edu.nuist.sms.dao.CourseDao;
import edu.nuist.sms.dao.GradeDao;
import edu.nuist.sms.dao.StudentDao;
import edu.nuist.sms.dao.TeacherDao;
import edu.nuist.sms.dao.TeachingAssignmentDao;
import edu.nuist.sms.dao.UserDao;

public final class SmsServices {
    private final SessionContext session = new SessionContext();
    private final AuthService auth;
    private final UserService users;
    private final ClassInfoService classes;
    private final StudentService students;
    private final TeacherService teachers;
    private final CourseService courses;
    private final TeachingAssignmentService assignments;
    private final GradeService grades;

    SmsServices(ConnectionProvider connections) {
        UserDao accounts = new UserDao(connections);
        PermissionGuard permissions = new PermissionGuard(session, accounts);
        auth = new AuthService(accounts, session, permissions);
        users = new UserService(accounts, permissions);
        classes = new ClassInfoService(new ClassInfoDao(connections), permissions);
        students = new StudentService(new StudentDao(connections), permissions);
        teachers = new TeacherService(new TeacherDao(connections), permissions);
        courses = new CourseService(new CourseDao(connections), permissions);
        TeachingAssignmentDao assignmentDao = new TeachingAssignmentDao(connections);
        assignments = new TeachingAssignmentService(assignmentDao, permissions);
        grades = new GradeService(new GradeDao(connections), assignmentDao, permissions);
    }

    public static SmsServices connect() {
        return new SmsServices(DatabaseConnection::open);
    }

    public SessionContext session() { return session; }

    public AuthService auth() { return auth; }

    public UserService users() { return users; }

    public ClassInfoService classes() { return classes; }

    public StudentService students() { return students; }

    public TeacherService teachers() { return teachers; }

    public CourseService courses() { return courses; }

    public TeachingAssignmentService assignments() { return assignments; }

    public GradeService grades() { return grades; }

    public static void initializeAdministrator(String username, char[] password) throws ServiceException {
        connect().users.bootstrap(username, password);
    }
}
