package edu.nuist.sms.entity;

import java.math.BigDecimal;
import java.util.List;

public record GradeStatistics(Summary overall, List<Group> classes, List<Group> courses, List<Group> terms,
                              List<Band> distribution) {
    public record Summary(long records, long students, BigDecimal average, BigDecimal highest, BigDecimal lowest,
                          long passedStudents, long failedStudents, BigDecimal passRate) {
    }

    public record Group(String code, String label, Summary summary, List<Band> distribution) {
    }

    public record Band(String label, long records, long students, BigDecimal recordShare) {
    }
}
