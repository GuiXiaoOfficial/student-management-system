package edu.nuist.sms.service;

public final class ServiceException extends Exception {
    ServiceException(String message) {
        super(message);
    }

    ServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
