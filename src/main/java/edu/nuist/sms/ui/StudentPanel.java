package edu.nuist.sms.ui;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Student;
import edu.nuist.sms.service.ClassInfoService;
import edu.nuist.sms.service.StudentService;

import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class StudentPanel extends ManagementPanel<Student> {
    private final StudentService service;
    private final ClassInfoService classService;
    private final JTextField studentNo = new JTextField(8);
    private final JTextField fullName = new JTextField(8);
    private final JComboBox<ClassOption> classFilter = new JComboBox<>();

    StudentPanel(StudentService service, ClassInfoService classService) {
        super("学生信息管理", "学号", "姓名", "班级编号", "班级名称");
        this.service = service;
        this.classService = classService;
        classFilter.setPreferredSize(new Dimension(145, classFilter.getPreferredSize().height));
        setClassOptions(classFilter, List.of(), true, null);
        addFilter("学号", studentNo);
        addFilter("姓名", fullName);
        addFilter("班级", classFilter);
        addQueryButton();
        studentNo.addActionListener(event -> queryFromInput());
        fullName.addActionListener(event -> queryFromInput());
    }

    @Override
    void reload(String notice) {
        String number = studentNo.getText();
        String name = fullName.getText();
        Long selectedClass = selectedClassId(classFilter);
        runQuery(notice + "正在查询学生…", notice + "查询失败。", () -> {
            List<ClassInfo> classes = classService.search("");
            Long classId = selectedClass;
            if (classId != null && classes.stream().noneMatch(row -> row.id() == selectedClass)) {
                classId = null;
            }
            return new SearchResult(classes, classId, service.search(number, name, classId));
        }, result -> {
            setClassOptions(classFilter, result.classes(), true, result.classId());
            String filterNotice = Objects.equals(selectedClass, result.classId())
                    ? "" : "原班级已不存在，已切换为全部班级。";
            showRows(notice + filterNotice, result.students(), row -> new Object[]{
                row.studentNo(), row.fullName(), row.classInfo().classNo(), row.classInfo().className()
            });
        });
    }

    @Override
    void openEditor(Student record) {
        runQuery("正在加载班级…", "加载班级失败。", () -> classService.search(""), classes -> {
            if (!isShowing()) {
                return;
            }
            if (classes.isEmpty()) {
                JOptionPane.showMessageDialog(this, "请先在班级管理中新增班级。",
                        "暂无可选班级", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            showEditor(record, classes);
        });
    }

    private void showEditor(Student record, List<ClassInfo> classes) {
        JTextField number = new JTextField(record == null ? "" : record.studentNo(), 20);
        JTextField name = new JTextField(record == null ? "" : record.fullName(), 20);
        JComboBox<ClassOption> classChoice = new JComboBox<>();
        setClassOptions(classChoice, classes, false, record == null ? null : record.classInfo().id());
        classChoice.setPreferredSize(new Dimension(230, classChoice.getPreferredSize().height));
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        fields.add(new JLabel("学号"));
        fields.add(number);
        fields.add(new JLabel("姓名"));
        fields.add(name);
        fields.add(new JLabel("班级"));
        fields.add(classChoice);
        EditorDialog.show(this, record == null ? "新增学生" : "编辑学生", fields, () -> {
            String newNumber = number.getText();
            String newName = name.getText();
            Long classId = selectedClassId(classChoice);
            return () -> {
                if (record == null) {
                    service.create(newNumber, newName, classId);
                } else {
                    service.update(record.id(), newNumber, newName, classId);
                }
                return null;
            };
        }, () -> reload("保存成功。"));
    }

    @Override
    void remove(Student record) {
        confirmAndDelete("学号为「" + record.studentNo() + "」的学生", () -> {
            service.delete(record.id());
            return null;
        });
    }

    private static Long selectedClassId(JComboBox<ClassOption> comboBox) {
        ClassOption selected = (ClassOption) comboBox.getSelectedItem();
        return selected == null ? null : selected.id();
    }

    private static void setClassOptions(JComboBox<ClassOption> comboBox, List<ClassInfo> classes,
                                        boolean includeAll, Long selectedId) {
        DefaultComboBoxModel<ClassOption> options = new DefaultComboBoxModel<>();
        ClassOption selected = null;
        if (includeAll) {
            selected = new ClassOption(null);
            options.addElement(selected);
        }
        for (ClassInfo row : classes) {
            ClassOption option = new ClassOption(row);
            options.addElement(option);
            if (Objects.equals(selectedId, option.id())) {
                selected = option;
            }
        }
        options.setSelectedItem(selected);
        comboBox.setModel(options);
    }

    private record SearchResult(List<ClassInfo> classes, Long classId, List<Student> students) {
    }

    private record ClassOption(ClassInfo classInfo) {
        Long id() {
            return classInfo == null ? null : classInfo.id();
        }

        @Override
        public String toString() {
            return classInfo == null ? "全部班级" : classInfo.classNo() + " " + classInfo.className();
        }
    }
}
