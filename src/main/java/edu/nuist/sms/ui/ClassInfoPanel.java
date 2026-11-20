package edu.nuist.sms.ui;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.service.ClassInfoService;

import java.awt.GridLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class ClassInfoPanel extends ManagementPanel<ClassInfo> {
    private final ClassInfoService service;
    private final JTextField keyword = new JTextField(18);

    ClassInfoPanel(ClassInfoService service) {
        super("班级管理", "班级编号", "班级名称");
        this.service = service;
        addFilter("编号或名称", keyword);
        addQueryButton();
        keyword.addActionListener(event -> queryFromInput());
    }

    @Override
    void reload(String notice) {
        String term = keyword.getText();
        runQuery(notice + "正在查询班级…", notice + "查询失败。", () -> service.search(term),
                classes -> showRows(notice, classes, row -> new Object[]{row.classNo(), row.className()}));
    }

    @Override
    void openEditor(ClassInfo record) {
        JTextField number = new JTextField(record == null ? "" : record.classNo(), 20);
        JTextField name = new JTextField(record == null ? "" : record.className(), 20);
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        fields.add(new JLabel("班级编号"));
        fields.add(number);
        fields.add(new JLabel("班级名称"));
        fields.add(name);
        EditorDialog.show(this, record == null ? "新增班级" : "编辑班级", fields, () -> {
            String newNumber = number.getText();
            String newName = name.getText();
            return () -> {
                if (record == null) {
                    service.create(newNumber, newName);
                } else {
                    service.update(record.id(), newNumber, newName);
                }
                return null;
            };
        }, () -> reload("保存成功。"));
    }

    @Override
    void remove(ClassInfo record) {
        confirmAndDelete("班级「" + record.classNo() + "」", () -> {
            service.delete(record.id());
            return null;
        });
    }
}
