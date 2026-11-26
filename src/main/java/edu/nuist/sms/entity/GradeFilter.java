package edu.nuist.sms.entity;

/** User-entered filters. Data scope is supplied separately by the service. */
public record GradeFilter(String studentNo, String studentName, String classNo, String courseNo,
                          String teacherNo, String term, String minimum, String maximum) {
    public static final GradeFilter ALL = new GradeFilter("", "", "", "", "", "", "", "");
}
