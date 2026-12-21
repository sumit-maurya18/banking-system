package com.banking.bankingSystem.dto.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface DailyTransactionVolumeReport {

    LocalDate getTransactionDate();

    String getTransactionType();

    Long getTransactionCount();

    BigDecimal getTotalAmount();
}