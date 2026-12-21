package com.banking.bankingSystem.dto.reporting;

public interface HighActivityAccountReport {

    Long getAccountId();

    String getAccountNumber();

    String getCustomerName();

    Long getTransactionCount();
}