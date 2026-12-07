package com.banking.model;

import java.math.BigDecimal;

public record TransactionRequest(
        String transactionId,
        TransactionType type,
        String sourceAccount,
        String destinationAccount,
        BigDecimal amount,
        String channel) {}