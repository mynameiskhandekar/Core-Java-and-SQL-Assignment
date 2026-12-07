package com.banking.exception;

public class InvalidTransactionException extends BankingException {
    public InvalidTransactionException(ErrorCategory category, String message) {
        super(category, message);
    }
}