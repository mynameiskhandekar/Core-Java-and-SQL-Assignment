package com.banking.model;

import com.banking.exception.ErrorCategory;

public record TransactionResult(
        String transactionId,
        TransactionStatus status,
        ErrorCategory errorCategory,
        String message) {}