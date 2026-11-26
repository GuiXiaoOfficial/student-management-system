package edu.nuist.sms.ui;

import edu.nuist.sms.entity.GradeStatistics;
import edu.nuist.sms.entity.GradeStatistics.Group;
import edu.nuist.sms.entity.GradeStatistics.Summary;
import edu.nuist.sms.service.GradeService;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

final class GradeStatisticsPanel extends JPanel {
    private final GradeService grades;
    private final GradeFilterFields filters = new GradeFilterFields();
    private final JPanel criteria = new JPanel(new GridLayout(0, 1));
    private final JLabel status = new JLabel(" ");
    private final JTabbedPane results = new JTabbedPane();
    private boolean busy;

    GradeStatisticsPanel(GradeService grades) {
        super(new BorderLayout(0, 10));
        this.grades = grades;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.add(new JLabel("统计分析"), BorderLayout.NORTH);
        for (var fields : filters.rows(true)) {
            JPanel row = new JPanel();
            row.setLayout(new BoxLayout(row, BoxLayout.LINE_AXIS));
            row.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            for (var field : fields) {
                JLabel label = new JLabel(field.label());
                label.setLabelFor(field.input());
                row.add(label);
                row.add(Box.createHorizontalStrut(6));
                Dimension size = field.input().getPreferredSize();
                field.input().setMinimumSize(new Dimension(64, size.height));
                field.input().setMaximumSize(size);
                row.add(field.input());
                row.add(Box.createHorizontalStrut(6));
                field.input().addActionListener(event -> activate());
            }
            criteria.add(row);
        }
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
        JButton query = new JButton("统计");
        query.addActionListener(event -> activate());
        JButton clear = new JButton("清空");
        clear.addActionListener(event -> {
            filters.clear();
            activate();
        });
        JButton refresh = new JButton("刷新");
        refresh.addActionListener(event -> activate());
        actions.add(query);
        actions.add(clear);
        actions.add(refresh);
        criteria.add(actions);
        header.add(criteria, BorderLayout.CENTER);
        header.add(status, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(results, BorderLayout.CENTER);
    }

    void activate() {
        if (busy) {
            return;
        }
        var filter = filters.value();
        setBusy(true);
        status.setText("正在统计…");
        SwingTasks.submit(() -> grades.statistics(filter), stats -> {
            showStatistics(stats);
            setBusy(false);
        }, message -> {
            results.removeAll();
            status.setText("统计失败。" + message);
            setBusy(false);
        });
    }

    private void showStatistics(GradeStatistics stats) {
        int selected = results.getSelectedIndex();
        results.removeAll();
        results.addTab("总览", overview(stats.overall()));
        results.addTab("按班级", groups("班级", stats.classes(), false));
        results.addTab("按课程", groups("课程", stats.courses(), false));
        results.addTab("按学期", groups("学期", stats.terms(), true));
        results.addTab("成绩分布", table(new String[]{"成绩区间", "成绩记录数", "区间内学生数", "记录占比"},
                stats.distribution().stream().map(band -> new Object[]{
                    band.label(), band.records(), band.students(), percent(band.recordShare())
                }).toList()));
        results.addTab("图表", GradeCharts.forStatistics(stats));
        results.setSelectedIndex(Math.max(0, selected));
        status.setText(stats.overall().records() == 0 ? "没有符合条件的成绩。" : "统计完成。");
    }

    private static JComponent overview(Summary metrics) {
        var values = List.of(
                new Object[]{"成绩记录数", metrics.records()}, new Object[]{"学生人数", metrics.students()},
                new Object[]{"平均分", decimal(metrics.average())}, new Object[]{"最高分", decimal(metrics.highest())},
                new Object[]{"最低分", decimal(metrics.lowest())}, new Object[]{"及格人数", metrics.passedStudents()},
                new Object[]{"不及格人数", metrics.failedStudents()},
                new Object[]{"及格率", percent(metrics.passRate())});
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(table(new String[]{"指标", "当前筛选结果"}, values), BorderLayout.CENTER);
        panel.add(new JLabel("<html>60 分及格。同一学生的所选成绩全部及格才计入及格人数。<br>"
                + "学生人数按学籍去重，成绩分布的占比按记录数计算。</html>"), BorderLayout.SOUTH);
        return panel;
    }

    private static JComponent groups(String title, List<Group> groups, boolean term) {
        String[] columns = term
                ? new String[]{title, "记录数", "人数", "平均分", "最高分", "最低分", "及格率",
                    "0–59.99", "60–69.99", "70–79.99", "80–89.99", "90–100"}
                : new String[]{title, "记录数", "人数", "平均分", "最高分", "最低分", "及格率"};
        List<Object[]> rows = groups.stream().map(group -> {
            Summary metrics = group.summary();
            if (term) {
                Object[] values = new Object[]{group.code(), metrics.records(), metrics.students(),
                    decimal(metrics.average()), decimal(metrics.highest()), decimal(metrics.lowest()),
                    percent(metrics.passRate()), 0, 0, 0, 0, 0};
                for (int index = 0; index < group.distribution().size(); index++) {
                    values[index + 7] = group.distribution().get(index).records();
                }
                return values;
            }
            return new Object[]{group.code() + " " + group.label(), metrics.records(), metrics.students(),
                decimal(metrics.average()), decimal(metrics.highest()), decimal(metrics.lowest()), percent(metrics.passRate())};
        }).toList();
        JScrollPane view = table(columns, rows);
        if (term) {
            JTable semesterTable = (JTable) view.getViewport().getView();
            semesterTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            semesterTable.getColumnModel().getColumn(0).setPreferredWidth(110);
        }
        return view;
    }

    private static JScrollPane table(String[] columns, List<Object[]> rows) {
        JTable table = new JTable(new DefaultTableModel(rows.toArray(Object[][]::new), columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        });
        table.setFillsViewportHeight(true);
        return new JScrollPane(table);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? "—" : value.toPlainString();
    }

    private static String percent(BigDecimal value) {
        return value == null ? "—" : decimal(value) + "%";
    }

    private void setBusy(boolean value) {
        busy = value;
        for (var row : criteria.getComponents()) {
            if (row instanceof JPanel panel) {
                for (var field : panel.getComponents()) {
                    field.setEnabled(!busy);
                }
            }
        }
    }
}
