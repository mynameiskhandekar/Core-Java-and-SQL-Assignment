package com.banking.exception;

/** Base class for all business exceptions. Carries the error category stored in the DB and logs. */
public class BankingException extends RuntimeException {
    private final ErrorCategory category;

    public BankingException(ErrorCategory category, String message) {
        super(message);
        this.category = category;
    }

    public ErrorCategory getCategory() { return category; }
}