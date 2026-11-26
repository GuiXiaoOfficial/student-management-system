package edu.nuist.sms.entity;

public record User(long id, String username, UserRole role, Long studentId, Long teacherId, boolean enabled) {
}
