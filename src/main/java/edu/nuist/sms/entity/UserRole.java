package edu.nuist.sms.entity;

public enum UserRole {
    ADMIN("管理员"), TEACHER("教师"), STUDENT("学生");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
