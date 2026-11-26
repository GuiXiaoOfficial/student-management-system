package edu.nuist.sms.ui;

import edu.nuist.sms.entity.GradeFilter;

import java.util.List;
import javax.swing.JTextField;

final class GradeFilterFields {
    private final JTextField studentNo = new JTextField(10);
    private final JTextField studentName = new JTextField(8);
    private final JTextField classNo = new JTextField(9);
    private final JTextField courseNo = new JTextField(9);
    private final JTextField teacherNo = new JTextField(9);
    private final JTextField term = new JTextField(11);
    private final JTextField minimum = new JTextField(5);
    private final JTextField maximum = new JTextField(5);

    List<List<Field>> rows(boolean statistics) {
        if (statistics) {
            return List.of(
                    List.of(new Field("学期", term), new Field("班级编号", classNo), new Field("课程编号", courseNo)),
                    List.of(new Field("教师编号", teacherNo), new Field("完整学号", studentNo)));
        }
        return List.of(
                List.of(new Field("学号", studentNo), new Field("姓名", studentName), new Field("班级编号", classNo)),
                List.of(new Field("课程编号", courseNo), new Field("教师编号", teacherNo), new Field("学期", term)),
                List.of(new Field("最低分", minimum), new Field("最高分", maximum)));
    }

    GradeFilter value() {
        return new GradeFilter(studentNo.getText(), studentName.getText(), classNo.getText(), courseNo.getText(),
                teacherNo.getText(), term.getText(), minimum.getText(), maximum.getText());
    }

    void clear() {
        for (JTextField input : List.of(studentNo, studentName, classNo, courseNo, teacherNo, term, minimum, maximum)) {
            input.setText("");
        }
    }

    record Field(String label, JTextField input) {
    }
}
