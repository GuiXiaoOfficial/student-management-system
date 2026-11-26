package edu.nuist.sms.ui;

import edu.nuist.sms.entity.NumberedEntry;
import edu.nuist.sms.service.NumberedEntryService;

import java.awt.GridLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

final class NumberedEntryPanel<T extends NumberedEntry> extends ManagementPanel<T> {
    private final NumberedEntryService<T> service;
    private final String subject;
    private final String numberLabel;
    private final String nameLabel;
    private final JTextField numberFilter = new JTextField(12);
    private final JTextField nameFilter = new JTextField(12);

    NumberedEntryPanel(String subject, String nameLabel, NumberedEntryService<T> service) {
        super(subject + "管理", subject + "编号", nameLabel);
        this.subject = subject;
        this.numberLabel = subject + "编号";
        this.nameLabel = nameLabel;
        this.service = service;
        addFilter(numberLabel, numberFilter);
        addFilter(nameLabel, nameFilter);
        addQueryButton();
        numberFilter.addActionListener(event -> queryFromInput());
        nameFilter.addActionListener(event -> queryFromInput());
    }

    @Override
    void reload(String notice) {
        String number = numberFilter.getText();
        String name = nameFilter.getText();
        runQuery(notice + "正在查询" + subject + "…", notice + "查询失败。", () -> service.search(number, name),
                rows -> showRows(notice, rows, row -> new Object[]{row.number(), row.name()}));
    }

    @Override
    void openEditor(T record) {
        JTextField number = new JTextField(record == null ? "" : record.number(), 20);
        JTextField name = new JTextField(record == null ? "" : record.name(), 20);
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 8));
        JLabel numberCaption = new JLabel(numberLabel);
        numberCaption.setLabelFor(number);
        JLabel nameCaption = new JLabel(nameLabel);
        nameCaption.setLabelFor(name);
        fields.add(numberCaption);
        fields.add(number);
        fields.add(nameCaption);
        fields.add(name);
        EditorDialog.show(this, (record == null ? "新增" : "编辑") + subject, fields, () -> {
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
    void remove(T record) {
        confirmAndDelete(subject + "「" + record.number() + "」", () -> {
            service.delete(record.id());
            return null;
        });
    }
}
