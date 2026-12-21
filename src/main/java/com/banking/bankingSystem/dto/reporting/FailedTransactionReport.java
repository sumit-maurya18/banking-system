package com.banking.bankingSystem.dto.reporting;

public interface FailedTransactionReport {

    String getErrorCategory();

    String getFailureReason();

    String getFailureStage();

    Long getFailureCount();
}