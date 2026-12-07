package com.banking.exception;

public class DuplicateTransactionException extends BankingException {
    public DuplicateTransactionException(String transactionId) {
        super(ErrorCategory.DUPLICATE_TRANSACTION, "Duplicate transaction id: " + transactionId);
    }
}