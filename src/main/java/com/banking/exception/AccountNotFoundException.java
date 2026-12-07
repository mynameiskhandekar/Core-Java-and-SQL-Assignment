package com.banking.exception;

public class AccountNotFoundException extends BankingException {
    public AccountNotFoundException(String accountId) {
        super(ErrorCategory.ACCOUNT_NOT_FOUND, "Account not found: " + accountId);
    }
}