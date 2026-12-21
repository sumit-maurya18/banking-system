package com.banking.bankingSystem.dto.reporting;

import java.math.BigDecimal;

public interface TopAccountReport {

    Long getAccountId();

    String getAccountNumber();

    String getCustomerName();

    Long getTransactionCount();

    BigDecimal getTotalAmount();
}