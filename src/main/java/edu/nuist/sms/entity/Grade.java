package edu.nuist.sms.entity;

import java.math.BigDecimal;

public record Grade(long id, long studentId, String studentNo, String studentName,
                    TeachingAssignment assignment, BigDecimal score) {
}
