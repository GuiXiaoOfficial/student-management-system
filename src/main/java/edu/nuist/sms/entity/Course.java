package edu.nuist.sms.entity;

public record Course(long id, String number, String name) implements NumberedEntry {
}
