package com.banking.bankingSystem.dto.reporting;

import java.math.BigDecimal;
import java.time.Instant;

public interface CustomerTransactionHistoryReport {

    String getTransactionId();

    String getTransactionType();

    BigDecimal getAmount();

    String getStatus();

    Instant getCreatedAt();

    Instant getCompletedAt();

    String getSourceAccountNumber();

    String getDestinationAccountNumber();
}