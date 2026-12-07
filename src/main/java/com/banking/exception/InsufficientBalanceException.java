package com.banking.exception;

public class InsufficientBalanceException extends BankingException {
    public InsufficientBalanceException(String accountId) {
        super(ErrorCategory.INSUFFICIENT_BALANCE, "Insufficient balance in account " + accountId);
    }
}