package edu.nuist.sms.ui;

import edu.nuist.sms.entity.GradeStatistics;
import edu.nuist.sms.entity.GradeStatistics.Group;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.NumberTickUnit;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.data.category.DefaultCategoryDataset;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;

final class GradeCharts {
    private GradeCharts() {
    }

    static JTabbedPane forStatistics(GradeStatistics stats) {
        var tabs = new JTabbedPane();
        tabs.addTab("班级平均分", averages("各班级平均成绩", "班级编号", stats.classes()));
        tabs.addTab("课程平均分", averages("各课程平均成绩", "课程编号", stats.courses()));

        var distribution = new DefaultCategoryDataset();
        var passing = new DefaultCategoryDataset();
        if (stats.overall().records() > 0) {
            stats.distribution().forEach(band -> distribution.addValue(band.records(), "记录数", band.label()));
            BigDecimal passRate = stats.overall().passRate();
            passing.addValue(passRate, "学生比例", "及格");
            passing.addValue(BigDecimal.valueOf(100).subtract(passRate), "学生比例", "未及格");
        }
        tabs.addTab("成绩分布", bars("成绩分布", "分数区间", "记录数", distribution, false));
        tabs.addTab("及格率", bars("学生及格率", "判定", "比例（%）", passing, true));
        return tabs;
    }

    private static JComponent averages(String title, String groupAxis, List<Group> groups) {
        var data = new DefaultCategoryDataset();
        groups.forEach(group -> data.addValue(group.summary().average(), "平均分", group.code()));
        return bars(title, groupAxis, "平均分", data, true);
    }

    private static JComponent bars(String title, String domain, String range, DefaultCategoryDataset data,
                                   boolean hundredScale) {
        if (data.getColumnCount() == 0) {
            return new JLabel("当前条件下没有可绘制的成绩数据。", SwingConstants.CENTER);
        }
        var chart = ChartFactory.createBarChart(title, domain, range, data, PlotOrientation.HORIZONTAL,
                false, true, false);
        Font text = new Font(Font.DIALOG, Font.PLAIN, 12);
        chart.getTitle().setFont(text.deriveFont(Font.BOLD, 16f));
        var plot = chart.getCategoryPlot();
        plot.getDomainAxis().setLabelFont(text);
        plot.getDomainAxis().setTickLabelFont(text);
        var axis = (NumberAxis) plot.getRangeAxis();
        axis.setLabelFont(text);
        axis.setTickLabelFont(text);
        if (hundredScale) {
            axis.setRange(0, 110);
            axis.setTickUnit(new NumberTickUnit(20));
        } else {
            axis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
            axis.setUpperMargin(0.18);
        }
        var renderer = (BarRenderer) plot.getRenderer();
        renderer.setSeriesPaint(0, new Color(73, 119, 166));
        renderer.setDefaultItemLabelFont(text);
        renderer.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator("{2}",
                new DecimalFormat("0.##")));
        renderer.setDefaultItemLabelsVisible(true);
        var view = new ChartPanel(chart);
        view.setPreferredSize(new Dimension(530, Math.max(310, data.getColumnCount() * 30 + 130)));
        return new JScrollPane(view);
    }
}
