package com.banking.model;

public enum TransactionStatus {
    SUCCESS, FAILED, REJECTED,
    /** Returned to the caller only; never stored (the DB CHECK constraint forbids it). */
    DUPLICATE
}