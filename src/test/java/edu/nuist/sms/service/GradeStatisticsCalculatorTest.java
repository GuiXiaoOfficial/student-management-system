package edu.nuist.sms.service;

import edu.nuist.sms.entity.ClassInfo;
import edu.nuist.sms.entity.Course;
import edu.nuist.sms.entity.Grade;
import edu.nuist.sms.entity.GradeStatistics.Band;
import edu.nuist.sms.entity.Teacher;
import edu.nuist.sms.entity.TeachingAssignment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GradeStatisticsCalculatorTest {
    @Test
    void calculatesScoresAndCountsEachStudentOnlyOnceForPassing() {
        var result = GradeStatisticsCalculator.calculate(List.of(
                grade(1, "59.99", 1, 1, "2026-1"), grade(1, "100.00", 1, 2, "2026-1"),
                grade(2, "60.00", 1, 1, "2026-1"), grade(3, "80.00", 1, 1, "2026-1")));
        var overall = result.overall();
        assertEquals(4, overall.records());
        assertEquals(3, overall.students());
        assertEquals(2, overall.passedStudents());
        assertEquals(1, overall.failedStudents());
        assertEquals(new BigDecimal("66.67"), overall.passRate());
        assertEquals(new BigDecimal("75.00"), overall.average());
        assertEquals(new BigDecimal("59.99"), overall.lowest());
        assertEquals(new BigDecimal("100.00"), overall.highest());
    }

    @Test
    void usesInclusiveBandBoundariesAndTracksRecordsAndPeopleSeparately() {
        var stats = GradeStatisticsCalculator.calculate(List.of(
                grade(1, "0", 1, 1, "2026-1"), grade(1, "59.99", 1, 2, "2026-1"),
                grade(2, "60", 1, 1, "2026-1"), grade(3, "69.99", 1, 1, "2026-1"),
                grade(4, "70", 1, 1, "2026-1"), grade(5, "79.99", 1, 1, "2026-1"),
                grade(6, "80", 1, 1, "2026-1"), grade(7, "89.99", 1, 1, "2026-1"),
                grade(8, "90", 1, 1, "2026-1"), grade(9, "100", 1, 1, "2026-1")));
        assertEquals(List.of(2L, 2L, 2L, 2L, 2L), stats.distribution().stream().map(Band::records).toList());
        assertEquals(1, stats.distribution().getFirst().students());
        assertEquals(new BigDecimal("20.00"), stats.distribution().getFirst().recordShare());
    }

    @Test
    void separatesClassesCoursesAndSemesterDistributions() {
        var stats = GradeStatisticsCalculator.calculate(List.of(
                grade(1, "99", 1, 1, "2026-1"), grade(2, "30", 2, 1, "2026-2"),
                grade(3, "80", 2, 2, "2026-2")));
        assertEquals(List.of("B1", "B2"), stats.classes().stream().map(group -> group.code()).toList());
        assertEquals(new BigDecimal("55.00"), stats.classes().getLast().summary().average());
        assertEquals(new BigDecimal("64.50"), stats.courses().getFirst().summary().average());
        assertEquals(new BigDecimal("50.00"), stats.terms().getLast().summary().passRate());
        assertEquals(List.of(1L, 0L, 0L, 1L, 0L),
                stats.terms().getLast().distribution().stream().map(Band::records).toList());
    }

    @Test
    void emptyDatasetHasNoMeanExtremaOrRate() {
        var stats = GradeStatisticsCalculator.calculate(List.of());
        assertEquals(0, stats.overall().records());
        assertNull(stats.overall().average());
        assertNull(stats.overall().highest());
        assertNull(stats.overall().lowest());
        assertNull(stats.overall().passRate());
        assertTrue(stats.classes().isEmpty());
        assertTrue(stats.distribution().stream().allMatch(band -> band.records() == 0 && band.recordShare() == null));
    }

    @Test
    void nullScoresAreNotCountedAsZeroOrFailingStudents() {
        var stats = GradeStatisticsCalculator.calculate(List.of(
                grade(1, null, 2, 1, "2026-2"), grade(2, "60", 1, 1, "2026-1")));
        assertEquals(1, stats.overall().records());
        assertEquals(0, stats.overall().failedStudents());
        assertEquals(new BigDecimal("60.00"), stats.overall().average());
        assertEquals(1, stats.classes().size());
        assertEquals(1, stats.terms().size());
    }

    private static Grade grade(long student, String score, long classId, long courseId, String term) {
        var assignment = new TeachingAssignment(30, new Teacher(40, "T01", "教师甲"),
                new Course(courseId, "C" + courseId, "课程"), new ClassInfo(classId, "B" + classId, "班级"), term);
        return new Grade(7, student, "S" + student, "学生", assignment, score == null ? null : new BigDecimal(score));
    }
}
