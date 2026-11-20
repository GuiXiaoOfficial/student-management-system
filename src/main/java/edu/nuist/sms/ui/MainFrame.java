package edu.nuist.sms.ui;

import edu.nuist.sms.config.DatabaseConnection;
import edu.nuist.sms.dao.ClassInfoDao;
import edu.nuist.sms.dao.StudentDao;
import edu.nuist.sms.service.ClassInfoService;
import edu.nuist.sms.service.StudentService;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeSelectionModel;

public final class MainFrame extends JFrame {
    private static final String TITLE = "学生管理系统";
    private static final String STUDENTS = "学生档案";
    private static final String CLASSES = "班级管理";
    private static final String PLACEHOLDER = "待实现";
    private static final String[] MODULES = {
        STUDENTS, "教师档案", CLASSES, "课程管理", "授课安排", "成绩管理", "成绩统计"
    };

    public MainFrame() {
        super(TITLE);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setJMenuBar(createMenuBar());

        DefaultMutableTreeNode root = new DefaultMutableTreeNode(TITLE);
        for (String module : MODULES) {
            root.add(new DefaultMutableTreeNode(module));
        }

        JTree navigation = new JTree(root);
        navigation.setRootVisible(false);
        navigation.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        JScrollPane navigationPane = new JScrollPane(navigation);
        navigationPane.setPreferredSize(new Dimension(190, 0));

        ClassInfoService classService = new ClassInfoService(new ClassInfoDao(DatabaseConnection::open));
        StudentService studentService = new StudentService(new StudentDao(DatabaseConnection::open));
        ClassInfoPanel classInfoPanel = new ClassInfoPanel(classService);
        StudentPanel studentPanel = new StudentPanel(studentService, classService);

        CardLayout cards = new CardLayout();
        JPanel content = new JPanel(cards);
        content.add(studentPanel, STUDENTS);
        content.add(classInfoPanel, CLASSES);
        content.add(createPlaceholder(navigation), PLACEHOLDER);

        navigation.addTreeSelectionListener(event -> {
            Object selected = navigation.getLastSelectedPathComponent();
            String module = selected == null ? "" : selected.toString();
            switch (module) {
                case STUDENTS -> {
                    cards.show(content, STUDENTS);
                    studentPanel.activate();
                }
                case CLASSES -> {
                    cards.show(content, CLASSES);
                    classInfoPanel.activate();
                }
                default -> cards.show(content, PLACEHOLDER);
            }
        });
        navigation.setSelectionRow(0);

        setContentPane(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, navigationPane, content));
        setMinimumSize(new Dimension(720, 460));
        setSize(960, 600);
        setLocationRelativeTo(null);
    }

    private static JPanel createPlaceholder(JTree navigation) {
        JLabel heading = new JLabel();
        DefaultTableModel model = new DefaultTableModel(new Object[]{"模块", "状态"}, 1) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        model.setValueAt("待实现", 0, 1);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(heading, BorderLayout.NORTH);
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(createActions(), BorderLayout.SOUTH);

        navigation.addTreeSelectionListener(event -> {
            Object selected = navigation.getLastSelectedPathComponent();
            String module = selected == null ? "请选择模块" : selected.toString();
            heading.setText(module);
            model.setValueAt(module, 0, 0);
        });
        return content;
    }

    private JMenuBar createMenuBar() {
        JMenuItem exit = new JMenuItem("退出");
        exit.addActionListener(event -> dispose());
        JMenu fileMenu = new JMenu("文件");
        fileMenu.add(exit);

        JMenuBar menuBar = new JMenuBar();
        menuBar.add(fileMenu);
        return menuBar;
    }

    private static JPanel createActions() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        for (String label : new String[]{"查询", "新增", "修改"}) {
            JButton button = new JButton(label);
            button.setEnabled(false);
            actions.add(button);
        }
        actions.add(new JLabel("业务功能待实现"));
        return actions;
    }
}
