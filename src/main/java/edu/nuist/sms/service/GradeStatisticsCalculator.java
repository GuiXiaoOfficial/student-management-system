package edu.nuist.sms.service;

import edu.nuist.sms.entity.Grade;
import edu.nuist.sms.entity.GradeStatistics;
import edu.nuist.sms.entity.GradeStatistics.Band;
import edu.nuist.sms.entity.GradeStatistics.Group;
import edu.nuist.sms.entity.GradeStatistics.Summary;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

final class GradeStatisticsCalculator {
    private static final BigDecimal PASS_MARK = BigDecimal.valueOf(60);
    private static final List<String> BAND_LABELS = List.of("0–59.99", "60–69.99", "70–79.99", "80–89.99", "90–100");

    private GradeStatisticsCalculator() {
    }

    static GradeStatistics calculate(List<Grade> rows) {
        List<Grade> graded = rows.stream().filter(row -> row.score() != null).toList();
        return new GradeStatistics(summarize(graded),
                groups(graded, row -> row.assignment().classInfo().classNo(),
                        row -> row.assignment().classInfo().className(), false),
                groups(graded, row -> row.assignment().course().number(),
                        row -> row.assignment().course().name(), false),
                groups(graded, row -> row.assignment().academicTerm(), row -> row.assignment().academicTerm(), true),
                distribution(graded));
    }

    private static List<Group> groups(List<Grade> graded, Function<Grade, String> code, Function<Grade, String> label,
                                      boolean includeDistribution) {
        Map<String, List<Grade>> grouped = graded.stream()
                .collect(Collectors.groupingBy(code, TreeMap::new, Collectors.toList()));
        return grouped.entrySet().stream()
                .map(group -> new Group(group.getKey(), label.apply(group.getValue().getFirst()),
                        summarize(group.getValue()),
                        includeDistribution ? distribution(group.getValue()) : List.of()))
                .toList();
    }

    private static Summary summarize(List<Grade> graded) {
        if (graded.isEmpty()) {
            return new Summary(0, 0, null, null, null, 0, 0, null);
        }

        Map<Long, Boolean> passing = new HashMap<>();
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal lowest = graded.getFirst().score();
        BigDecimal highest = lowest;
        for (Grade row : graded) {
            BigDecimal score = row.score();
            sum = sum.add(score);
            lowest = lowest.min(score);
            highest = highest.max(score);
            passing.merge(row.studentId(), score.compareTo(PASS_MARK) >= 0, (left, right) -> left && right);
        }

        long passed = passing.values().stream().filter(Boolean.TRUE::equals).count();
        return new Summary(graded.size(), passing.size(),
                sum.divide(BigDecimal.valueOf(graded.size()), 2, RoundingMode.HALF_UP),
                highest, lowest, passed, passing.size() - passed, percent(passed, passing.size()));
    }

    private static List<Band> distribution(List<Grade> graded) {
        List<List<Grade>> bins = new ArrayList<>(BAND_LABELS.size());
        for (String ignored : BAND_LABELS) {
            bins.add(new ArrayList<>());
        }
        for (Grade grade : graded) {
            BigDecimal score = grade.score();
            int band = score.compareTo(PASS_MARK) < 0 ? 0 : Math.min(score.intValue() / 10 - 5, 4);
            bins.get(band).add(grade);
        }
        List<Band> result = new ArrayList<>(BAND_LABELS.size());
        for (int index = 0; index < BAND_LABELS.size(); index++) {
            List<Grade> bucket = bins.get(index);
            long students = bucket.stream().map(Grade::studentId).distinct().count();
            result.add(new Band(BAND_LABELS.get(index), bucket.size(), students, percent(bucket.size(), graded.size())));
        }
        return List.copyOf(result);
    }

    private static BigDecimal percent(long count, long total) {
        return total == 0 ? null : BigDecimal.valueOf(count).movePointRight(2)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
