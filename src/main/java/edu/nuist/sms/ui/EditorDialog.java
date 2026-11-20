package edu.nuist.sms.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

final class EditorDialog {
    private EditorDialog() {
    }

    static void show(Component owner, String title, JPanel fields,
                     Supplier<Callable<Void>> prepareSave, Runnable afterSave) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(owner), title,
                Dialog.ModalityType.DOCUMENT_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JButton save = new JButton("保存");
        JButton cancel = new JButton("取消");
        cancel.addActionListener(event -> dialog.dispose());
        save.addActionListener(event -> {
            Callable<Void> work = prepareSave.get();
            setSaving(dialog, fields, save, cancel, true);
            SwingTasks.submit(work, unused -> {
                dialog.dispose();
                afterSave.run();
            }, message -> {
                setSaving(dialog, fields, save, cancel, false);
                JOptionPane.showMessageDialog(dialog, message, "保存失败", JOptionPane.ERROR_MESSAGE);
            });
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        buttons.add(save);
        buttons.add(cancel);
        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(fields, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void setSaving(JDialog dialog, JPanel fields, JButton save, JButton cancel, boolean saving) {
        dialog.setDefaultCloseOperation(saving ? JDialog.DO_NOTHING_ON_CLOSE : JDialog.DISPOSE_ON_CLOSE);
        for (Component field : fields.getComponents()) {
            field.setEnabled(!saving);
        }
        save.setText(saving ? "保存中…" : "保存");
        save.setEnabled(!saving);
        cancel.setEnabled(!saving);
    }
}
