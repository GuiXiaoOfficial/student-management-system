package edu.nuist.sms.service;

import edu.nuist.sms.entity.UserRole;

enum Permission {
    MANAGE_DATA, MANAGE_USERS, VIEW_OWN_TEACHER, VIEW_OWN_ASSIGNMENTS, VIEW_OWN_STUDENT,
    VIEW_GRADES, WRITE_GRADES, DELETE_GRADES;

    boolean allows(UserRole role) {
        return switch (this) {
            case MANAGE_DATA, MANAGE_USERS, DELETE_GRADES -> role == UserRole.ADMIN;
            case VIEW_GRADES -> true;
            case WRITE_GRADES -> role == UserRole.ADMIN || role == UserRole.TEACHER;
            case VIEW_OWN_TEACHER, VIEW_OWN_ASSIGNMENTS -> role == UserRole.TEACHER;
            case VIEW_OWN_STUDENT -> role == UserRole.STUDENT;
        };
    }
}
