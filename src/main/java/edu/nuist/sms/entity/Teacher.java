package edu.nuist.sms.entity;

public record Teacher(long id, String number, String name) implements NumberedEntry {
}
