package edu.nuist.sms.ui;

import edu.nuist.sms.entity.TeachingAssignment;
import edu.nuist.sms.service.ClassInfoService;
import edu.nuist.sms.service.CourseService;
import edu.nuist.sms.service.ServiceException;
import edu.nuist.sms.service.TeacherService;
import edu.nuist.sms.service.TeachingAssignmentService;

import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class TeachingAssignmentPanel extends ManagementPanel<TeachingAssignment> {
    private static final Choice ALL = new Choice(null, "全部");
    private final TeachingAssignmentService service;
    private final TeacherService teachers;
    private final CourseService courses;
    private final ClassInfoService classes;
    private final JComboBox<Choice> teacherFilter = filterBox();
    private final JComboBox<Choice> courseFilter = filterBox();
    private final JComboBox<Choice> classFilter = filterBox();
    private final JTextField termFilter = new JTextField(15);

    TeachingAssignmentPanel(TeachingAssignmentService service, TeacherService teachers,
                            CourseService courses, ClassInfoService classes) {
        super("授课安排", "教师编号", "教师姓名", "课程编号", "课程名称", "班级编号", "班级名称", "学期");
        this.service = service;
        this.teachers = teachers;
        this.courses = courses;
        this.classes = classes;

        addFilter("教师", teacherFilter);
        addFilter("课程", courseFilter);
        addFilter("班级", classFilter);
        addFilterRow();
        addFilter("学期", termFilter);
        addQueryButton();
        termFilter.addActionListener(event -> queryFromInput());
    }

    @Override
    void reload(String notice) {
        Selection requested = selectionOf(teacherFilter, courseFilter, classFilter, termFilter);
        runQuery(notice + "正在查询授课安排…", notice + "查询失败。", () -> {
            Choices choices = loadChoices();
            Selection filters = new Selection(availableId(choices.teachers(), requested.teacherId()),
                    availableId(choices.courses(), requested.courseId()),
                    availableId(choices.classes(), requested.classId()), requested.term());
            List<TeachingAssignment> rows = service.search(filters.teacherId(), filters.courseId(),
                    filters.classId(), filters.term());
            return new SearchResult(choices, filters, rows);
        }, result -> {
            Selection filters = result.filters();
            setChoices(teacherFilter, result.choices().teachers(), filters.teacherId(), ALL);
            setChoices(courseFilter, result.choices().courses(), filters.courseId(), ALL);
            setChoices(classFilter, result.choices().classes(), filters.classId(), ALL);
            String changed = requested.equals(filters) ? "" : "已将失效的筛选项切换为全部。";
            showRows(notice + changed, result.rows(), row -> new Object[]{
                row.teacher().number(), row.teacher().name(), row.course().number(), row.course().name(),
                row.classInfo().classNo(), row.classInfo().className(), row.academicTerm()
            });
        });
    }

    @Override
    void openEditor(TeachingAssignment record) {
        runQuery("正在加载教师、课程和班级…", "加载选项失败。", this::loadChoices, choices -> {
            if (!isShowing()) {
                return;
            }
            if (choices.teachers().isEmpty() || choices.courses().isEmpty() || choices.classes().isEmpty()) {
                JOptionPane.showMessageDialog(this, "请先维护教师、课程和班级，再创建或编辑授课安排。",
                        "缺少可选记录", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            showEditor(record, choices);
        });
    }

    private void showEditor(TeachingAssignment record, Choices choices) {
        JComboBox<Choice> teacher = new JComboBox<>();
        JComboBox<Choice> course = new JComboBox<>();
        JComboBox<Choice> classInfo = new JComboBox<>();
        teacher.setPrototypeDisplayValue(new Choice(null, "示例编号 教师姓名"));
        course.setPrototypeDisplayValue(new Choice(null, "示例编号 课程名称"));
        classInfo.setPrototypeDisplayValue(new Choice(null, "示例编号 班级名称"));
        setChoices(teacher, choices.teachers(), record == null ? null : record.teacher().id(), null);
        setChoices(course, choices.courses(), record == null ? null : record.course().id(), null);
        setChoices(classInfo, choices.classes(), record == null ? null : record.classInfo().id(), null);
        JTextField term = new JTextField(record == null ? "" : record.academicTerm(), 18);

        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        addField(fields, "教师", teacher);
        addField(fields, "课程", course);
        addField(fields, "班级", classInfo);
        addField(fields, "学期（如 2026-2027-1）", term);
        EditorDialog.show(this, record == null ? "新增授课安排" : "编辑授课安排", fields, () -> {
            Selection values = selectionOf(teacher, course, classInfo, term);
            return () -> {
                if (record == null) {
                    service.create(values.teacherId(), values.courseId(), values.classId(), values.term());
                } else {
                    service.update(record.id(), values.teacherId(), values.courseId(), values.classId(), values.term());
                }
                return null;
            };
        }, () -> reload("保存成功。"));
    }

    @Override
    void remove(TeachingAssignment record) {
        String label = "授课安排「" + record.teacher().name() + " / " + record.course().name()
                + " / " + record.classInfo().className() + " / " + record.academicTerm() + "」";
        confirmAndDelete(label, () -> {
            service.delete(record.id());
            return null;
        });
    }

    private Choices loadChoices() throws ServiceException {
        return new Choices(
                teachers.search("", "").stream().map(row -> choice(row.id(), row.number(), row.name())).toList(),
                courses.search("", "").stream().map(row -> choice(row.id(), row.number(), row.name())).toList(),
                classes.search("").stream().map(row -> choice(row.id(), row.classNo(), row.className())).toList());
    }

    private static JComboBox<Choice> filterBox() {
        JComboBox<Choice> box = new JComboBox<>(new Choice[]{ALL});
        box.setPrototypeDisplayValue(new Choice(null, "编号及名称"));
        return box;
    }

    private static Choice choice(long id, String number, String name) {
        return new Choice(id, number + " " + name);
    }

    private static Long availableId(List<Choice> choices, Long id) {
        return choices.stream().anyMatch(choice -> choice.id().equals(id)) ? id : null;
    }

    private static void setChoices(JComboBox<Choice> box, List<Choice> choices, Long id, Choice fallback) {
        DefaultComboBoxModel<Choice> model = new DefaultComboBoxModel<>();
        if (fallback != null) {
            model.addElement(fallback);
        }
        model.addAll(choices);
        Choice selected = choices.stream().filter(choice -> Objects.equals(choice.id(), id))
                .findFirst().orElse(fallback);
        model.setSelectedItem(selected);
        box.setModel(model);
    }

    private static Selection selectionOf(JComboBox<Choice> teacher, JComboBox<Choice> course,
                                         JComboBox<Choice> classInfo, JTextField term) {
        return new Selection(selectedId(teacher), selectedId(course), selectedId(classInfo), term.getText());
    }

    private static Long selectedId(JComboBox<Choice> box) {
        return box.getSelectedItem() instanceof Choice choice ? choice.id() : null;
    }

    private static void addField(JPanel fields, String text, JComponent input) {
        JLabel label = new JLabel(text);
        label.setLabelFor(input);
        fields.add(label);
        fields.add(input);
    }

    private record Choice(Long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record Choices(List<Choice> teachers, List<Choice> courses, List<Choice> classes) {
    }

    private record Selection(Long teacherId, Long courseId, Long classId, String term) {
    }

    private record SearchResult(Choices choices, Selection filters, List<TeachingAssignment> rows) {
    }
}
