package edu.nuist.sms.ui;

import edu.nuist.sms.entity.Grade;
import edu.nuist.sms.entity.Student;
import edu.nuist.sms.entity.TeachingAssignment;
import edu.nuist.sms.service.GradeService;

import java.awt.GridLayout;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class GradePanel extends ManagementPanel<Grade> {
    private final GradeService grades;
    private final GradeFilterFields filters = new GradeFilterFields();

    GradePanel(GradeService grades, boolean editable, boolean deletable) {
        super(editable ? "成绩管理" : "成绩查询", !editable, deletable,
                "学号", "学生姓名", "授课班级", "课程编号", "课程名称", "教师", "学期", "成绩");
        this.grades = grades;
        setColumnComparator(7, Comparator.<BigDecimal>naturalOrder());
        if (!editable) {
            addFilterRow();
        }
        List<List<GradeFilterFields.Field>> rows = filters.rows(false);
        for (int index = 0; index < rows.size(); index++) {
            if (index > 0) {
                addFilterRow();
            }
            for (GradeFilterFields.Field field : rows.get(index)) {
                addFilter(field.label(), field.input());
                field.input().addActionListener(event -> queryFromInput());
            }
        }
        addQueryButton();
        addFilterAction("清空", () -> {
            filters.clear();
            reload("");
        });
    }

    @Override
    void reload(String notice) {
        var filter = filters.value();
        runQuery(notice + "正在查询成绩…", "查询失败。", () -> grades.search(filter),
                rows -> showRows(notice, rows, GradePanel::cells));
    }

    private static Object[] cells(Grade row) {
        TeachingAssignment a = row.assignment();
        return new Object[]{row.studentNo(), row.studentName(), a.classInfo().className(), a.course().number(),
                a.course().name(), a.teacher().name(), a.academicTerm(), row.score()};
    }

    @Override
    void openEditor(Grade record) {
        if (record != null) {
            editScore(record);
            return;
        }
        runQuery("正在查询可录入的授课安排…", "查询失败。", grades::availableAssignments, assignments -> {
            if (!isShowing()) {
                return;
            }
            if (assignments.isEmpty()) {
                JOptionPane.showMessageDialog(this, "权限范围内暂无授课安排。", "新增成绩",
                        JOptionPane.INFORMATION_MESSAGE);
            } else {
                new EntryForm(assignments).show();
            }
        });
    }

    private void editScore(Grade record) {
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        addField(fields, "学生", new JLabel(record.studentNo() + " " + record.studentName()));
        addField(fields, "授课安排", new JLabel(assignmentLabel(record.assignment())));
        JTextField score = new JTextField(record.score() == null ? "" : record.score().toPlainString(), 10);
        addField(fields, "成绩（0–100）", score);
        EditorDialog.show(this, "修改成绩", fields, () -> {
            String value = score.getText();
            return () -> {
                grades.updateScore(record.id(), value);
                return null;
            };
        }, () -> reload("成绩已保存。"));
    }

    @Override
    void remove(Grade record) {
        String target = "「" + record.studentNo() + " · " + record.assignment().course().name() + "」的成绩";
        int choice = JOptionPane.showConfirmDialog(this, "将删除" + target + "，是否继续？", "确认删除成绩",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            confirmAndDelete(target, () -> {
                grades.delete(record.id());
                return null;
            });
        }
    }

    private static String assignmentLabel(TeachingAssignment assignment) {
        return assignment.academicTerm() + " · " + assignment.classInfo().classNo() + " · "
                + assignment.course().number() + " " + assignment.course().name() + " · " + assignment.teacher().name();
    }

    private static void addField(JPanel fields, String text, JComponent component) {
        JLabel label = new JLabel(text);
        label.setLabelFor(component);
        fields.add(label);
        fields.add(component);
    }

    private static long selectedId(JComboBox<Choice> box) {
        return box.getSelectedItem() instanceof Choice choice ? choice.id() : 0;
    }

    private record Choice(long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final class EntryForm {
        private final JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        private final JComboBox<Choice> assignment = new JComboBox<>();
        private final JComboBox<Choice> student = new JComboBox<>();
        private final JTextField score = new JTextField(10);
        private final JLabel enrollmentStatus = new JLabel("请先选择授课安排。");
        private int request;

        EntryForm(List<TeachingAssignment> available) {
            assignment.setPrototypeDisplayValue(new Choice(0, "2026-2027-1 · 班级编号 · 课程编号 课程名称 · 教师"));
            for (TeachingAssignment item : available) {
                assignment.addItem(new Choice(item.id(), assignmentLabel(item)));
            }
            assignment.setSelectedIndex(-1);
            student.setEnabled(false);
            student.setPrototypeDisplayValue(new Choice(0, "学生学号  学生姓名"));
            addField(fields, "授课安排", assignment);
            addField(fields, "学生", student);
            addField(fields, "成绩（0–100）", score);
            fields.add(new JLabel("可录入学生"));
            fields.add(enrollmentStatus);
            assignment.addActionListener(event -> loadStudents());
        }

        void show() {
            EditorDialog.show(GradePanel.this, "录入成绩", fields, () -> {
                long assignmentId = selectedId(assignment);
                long studentId = selectedId(student);
                String value = score.getText();
                return () -> {
                    grades.create(assignmentId, studentId, value);
                    return null;
                };
            }, () -> reload("成绩已录入。"));
        }

        private void loadStudents() {
            long id = selectedId(assignment);
            int sequence = ++request;
            student.removeAllItems();
            student.setEnabled(false);
            if (id == 0) {
                enrollmentStatus.setText("请先选择授课安排。");
                return;
            }
            enrollmentStatus.setText("正在读取授课班级…");
            SwingTasks.submit(() -> grades.eligibleStudents(id), rows -> {
                if (sequence == request && fields.isShowing()) {
                    for (Student row : rows) {
                        student.addItem(new Choice(row.id(), row.studentNo() + " " + row.fullName()));
                    }
                    student.setSelectedIndex(-1);
                    student.setEnabled(!rows.isEmpty() && assignment.isEnabled());
                    enrollmentStatus.setText(rows.isEmpty() ? "该班级暂无可录入学生。" : "请选择学生。");
                }
            }, message -> {
                if (sequence == request && fields.isShowing()) {
                    enrollmentStatus.setText("读取失败。");
                    JOptionPane.showMessageDialog(fields, message, "成绩录入", JOptionPane.ERROR_MESSAGE);
                }
            });
        }
    }
}
