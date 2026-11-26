package edu.nuist.sms.entity;

public record TeachingAssignment(long id, Teacher teacher, Course course, ClassInfo classInfo,
                                 String academicTerm) {
}
