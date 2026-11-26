package edu.nuist.sms.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;

abstract class ManagementPanel<T> extends JPanel {
    private final JPanel filters = new JPanel(new GridLayout(0, 1));
    private JPanel filterRow;
    private final List<JComponent> filterInputs = new ArrayList<>();
    private final JButton query = new JButton("查询");
    private final JButton refresh = new JButton("刷新");
    private final JButton add = new JButton("新增");
    private final JButton edit = new JButton("编辑");
    private final JButton delete = new JButton("删除");
    private final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
    private final List<JButton> rowActions = new ArrayList<>();
    private final JLabel status = new JLabel(" ");
    private final RowModel<T> model;
    private final JTable table;
    private boolean busy;

    ManagementPanel(String title, String... columns) {
        this(title, false, columns);
    }

    ManagementPanel(String title, boolean readOnly, String... columns) {
        this(title, readOnly, true, columns);
    }

    ManagementPanel(String title, boolean readOnly, boolean deletable, String... columns) {
        super(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        if (!readOnly) {
            addFilterRow();
        }

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.add(new JLabel(title), BorderLayout.NORTH);
        header.add(filters, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        model = new RowModel<>(List.of(columns));
        table = new JTable(model);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        if (!readOnly) {
            actions.add(add);
            actions.add(edit);
            if (deletable) {
                actions.add(delete);
            }
        }
        actions.add(refresh);
        JPanel footer = new JPanel(new BorderLayout(0, 6));
        footer.add(actions, BorderLayout.NORTH);
        footer.add(status, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        query.addActionListener(event -> reload(""));
        refresh.addActionListener(event -> reload(""));
        if (!readOnly) {
            add.addActionListener(event -> openEditor(null));
            edit.addActionListener(event -> withSelection(this::openEditor));
            if (deletable) {
                delete.addActionListener(event -> withSelection(this::remove));
            }
        }
        table.getSelectionModel().addListSelectionListener(event -> updateButtons());
        updateButtons();
    }

    final void addFilter(String label, JComponent input) {
        JLabel fieldLabel = new JLabel(label);
        fieldLabel.setLabelFor(input);
        Dimension preferred = input.getPreferredSize();
        input.setMinimumSize(new Dimension(Math.min(preferred.width, 64), preferred.height));
        addFilterControl(fieldLabel);
        addFilterControl(input);
        filterInputs.add(input);
    }

    final void addQueryButton() {
        addFilterControl(query);
    }

    final void addFilterAction(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        addFilterControl(button);
        filterInputs.add(button);
    }

    final void setColumnComparator(int column, Comparator<?> comparator) {
        ((TableRowSorter<?>) table.getRowSorter()).setComparator(column, comparator);
    }

    final void addRowAction(String label, Consumer<T> action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> withSelection(action));
        rowActions.add(button);
        actions.add(button);
        updateButtons();
    }

    final void addFilterRow() {
        filterRow = new JPanel();
        filterRow.setLayout(new BoxLayout(filterRow, BoxLayout.LINE_AXIS));
        filterRow.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        filters.add(filterRow);
    }

    private void addFilterControl(JComponent control) {
        if (filterRow.getComponentCount() > 0) {
            filterRow.add(Box.createHorizontalStrut(6));
        }
        control.setAlignmentY(CENTER_ALIGNMENT);
        control.setMaximumSize(control.getPreferredSize());
        filterRow.add(control);
    }

    final void queryFromInput() {
        query.doClick();
    }

    final void activate() {
        if (!busy) {
            reload("");
        }
    }

    abstract void reload(String notice);

    abstract void openEditor(T record);

    abstract void remove(T record);

    final <R> void runQuery(String activity, String failurePrefix, Callable<R> work, Consumer<R> success) {
        String previousStatus = status.getText();
        setBusy(true);
        status.setText(activity);
        SwingTasks.submit(work, result -> {
            setBusy(false);
            status.setText(previousStatus);
            success.accept(result);
        }, message -> {
            setBusy(false);
            status.setText(failurePrefix + message);
        });
    }

    final void showRows(String notice, List<T> results, Function<T, Object[]> toCells) {
        table.clearSelection();
        model.replaceRows(results, toCells);
        status.setText(notice + (results.isEmpty() ? "没有符合条件的记录。" : "共 " + results.size() + " 条记录。"));
    }

    final void confirmAndDelete(String recordLabel, Callable<Void> work) {
        int choice = JOptionPane.showConfirmDialog(this, "确定删除" + recordLabel + "吗？",
                "确认删除", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        setBusy(true);
        status.setText("正在删除…");
        SwingTasks.submit(work, unused -> {
            setBusy(false);
            reload("删除成功。");
        }, message -> {
            setBusy(false);
            status.setText("删除失败。" + message);
            JOptionPane.showMessageDialog(this, message, "删除失败", JOptionPane.ERROR_MESSAGE);
        });
    }

    private void withSelection(Consumer<T> action) {
        int index = table.getSelectedRow();
        if (index >= 0) {
            action.accept(model.recordAt(table.convertRowIndexToModel(index)));
        }
    }

    private void setBusy(boolean value) {
        busy = value;
        for (JComponent input : filterInputs) {
            input.setEnabled(!busy);
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean hasSelection = table.getSelectedRow() >= 0;
        query.setEnabled(!busy);
        refresh.setEnabled(!busy);
        add.setEnabled(!busy);
        edit.setEnabled(!busy && hasSelection);
        delete.setEnabled(!busy && hasSelection);
        rowActions.forEach(button -> button.setEnabled(!busy && hasSelection));
    }

    private static final class RowModel<T> extends AbstractTableModel {
        private final List<String> columns;
        private List<Row<T>> rows = List.of();

        private RowModel(List<String> columns) {
            this.columns = columns;
        }

        private void replaceRows(List<T> results, Function<T, Object[]> toCells) {
            rows = results.stream().map(record -> new Row<>(record, toCells.apply(record))).toList();
            fireTableDataChanged();
        }

        private T recordAt(int row) {
            return rows.get(row).record();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.size();
        }

        @Override
        public String getColumnName(int column) {
            return columns.get(column);
        }

        @Override
        public Object getValueAt(int row, int column) {
            return rows.get(row).cells()[column];
        }
    }

    private record Row<T>(T record, Object[] cells) {
    }
}
