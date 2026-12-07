package com.banking.model;

import java.math.BigDecimal;

public record Account(String accountId, BigDecimal balance, String status) {}