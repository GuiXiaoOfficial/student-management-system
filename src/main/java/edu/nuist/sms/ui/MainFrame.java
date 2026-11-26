package edu.nuist.sms.ui;

import edu.nuist.sms.entity.TeachingAssignment;
import edu.nuist.sms.entity.User;
import edu.nuist.sms.entity.UserRole;
import edu.nuist.sms.service.SmsServices;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTree;
import javax.swing.Timer;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeSelectionModel;

public final class MainFrame extends JFrame {
    private static final String TITLE = "学生管理系统";
    private final SmsServices services;
    private final Timer sessionMonitor;
    private boolean checkingSession;

    MainFrame(SmsServices services) {
        super(TITLE);
        this.services = services;
        User user = services.session().currentUser().orElseThrow();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setJMenuBar(createMenuBar());

        Map<String, JPanel> panels = panelsFor(user);
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(TITLE);
        CardLayout cards = new CardLayout();
        JPanel content = new JPanel(cards);
        panels.forEach((module, panel) -> {
            root.add(new DefaultMutableTreeNode(module));
            content.add(panel, module);
        });

        JTree navigation = new JTree(root);
        navigation.setRootVisible(false);
        navigation.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        JScrollPane navigationPane = new JScrollPane(navigation);
        navigationPane.setPreferredSize(new Dimension(190, 0));
        navigation.addTreeSelectionListener(event -> {
            Object selected = navigation.getLastSelectedPathComponent();
            if (selected != null) {
                String module = selected.toString();
                cards.show(content, module);
                if (panels.get(module) instanceof ManagementPanel<?> management) {
                    management.activate();
                } else if (panels.get(module) instanceof GradeStatisticsPanel statistics) {
                    statistics.activate();
                }
            }
        });

        JPanel identity = new JPanel(new BorderLayout(16, 0));
        identity.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        identity.add(new JLabel("当前用户  " + user.username()), BorderLayout.CENTER);
        identity.add(new JLabel("角色  " + user.role()), BorderLayout.EAST);
        JPanel view = new JPanel(new BorderLayout());
        view.add(identity, BorderLayout.NORTH);
        view.add(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, navigationPane, content), BorderLayout.CENTER);
        setContentPane(view);
        setMinimumSize(new Dimension(720, 460));
        setSize(960, 600);
        setLocationRelativeTo(null);

        sessionMonitor = new Timer(3000, event -> refreshSession());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                sessionMonitor.stop();
                services.auth().logout();
            }
        });
        navigation.setSelectionRow(0);
        sessionMonitor.start();
    }

    private Map<String, JPanel> panelsFor(User user) {
        Map<String, JPanel> panels = new LinkedHashMap<>();
        switch (user.role()) {
            case ADMIN -> {
                panels.put("学生档案", new StudentPanel(services.students(), services.classes()));
                panels.put("教师管理", new NumberedEntryPanel<>("教师", "姓名", services.teachers()));
                panels.put("班级管理", new ClassInfoPanel(services.classes()));
                panels.put("课程管理", new NumberedEntryPanel<>("课程", "课程名称", services.courses()));
                panels.put("授课安排", new TeachingAssignmentPanel(
                        services.assignments(), services.teachers(), services.courses(), services.classes()));
                panels.put("用户账号管理", new UserManagementPanel(services));
            }
            case TEACHER -> {
                panels.put("我的教师信息", new ReadOnlyPanel<>("我的教师信息", new String[]{"教师编号", "姓名"},
                        () -> List.of(services.teachers().ownProfile()),
                        row -> new Object[]{row.number(), row.name()}));
                panels.put("我的授课安排", new ReadOnlyPanel<>("我的授课安排",
                        new String[]{"课程编号", "课程名称", "班级编号", "班级名称", "学期"},
                        services.assignments()::ownAssignments,
                        MainFrame::assignmentCells));
            }
            case STUDENT -> panels.put("我的学生档案",
                    new ReadOnlyPanel<>("我的学生档案", new String[]{"学号", "姓名", "班级编号", "班级名称"},
                            () -> List.of(services.students().ownProfile()),
                            row -> new Object[]{row.studentNo(), row.fullName(),
                                    row.classInfo().classNo(), row.classInfo().className()}));
        }
        if (user.role() != UserRole.STUDENT) {
            panels.put("成绩管理", new GradePanel(services.grades(), true,
                    user.role() == UserRole.ADMIN));
        }
        panels.put("成绩查询", new GradePanel(services.grades(), false, false));
        panels.put("统计分析", new GradeStatisticsPanel(services.grades()));
        return panels;
    }

    private static Object[] assignmentCells(TeachingAssignment row) {
        return new Object[]{row.course().number(), row.course().name(), row.classInfo().classNo(),
                row.classInfo().className(), row.academicTerm()};
    }

    private JMenuBar createMenuBar() {
        JMenuItem logout = new JMenuItem("退出登录");
        logout.addActionListener(event -> returnToLogin("已退出登录。"));
        JMenuItem exit = new JMenuItem("退出应用");
        exit.addActionListener(event -> dispose());
        JMenu fileMenu = new JMenu("文件");
        fileMenu.add(logout);
        fileMenu.add(exit);
        JMenuBar menuBar = new JMenuBar();
        menuBar.add(fileMenu);
        return menuBar;
    }

    private void refreshSession() {
        if (services.session().currentUser().isEmpty()) {
            returnToLogin("会话已失效，请重新登录。");
        } else if (!checkingSession) {
            checkingSession = true;
            SwingTasks.submit(() -> {
                services.auth().checkSession();
                return null;
            }, unused -> checkingSession = false, message -> {
                checkingSession = false;
                if (isDisplayable() && services.session().currentUser().isEmpty()) {
                    returnToLogin(message);
                }
            });
        }
    }

    private void returnToLogin(String notice) {
        sessionMonitor.stop();
        services.auth().logout();
        dispose();
        LoginFrame.open(false, notice);
    }
}
