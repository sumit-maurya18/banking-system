package com.banking.bankingSystem.service.reporting;

import com.banking.bankingSystem.dto.reporting.*;

import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

public interface TransactionReportingService {

    List<TopAccountReport> getTopAccounts();

    List<FailedTransactionReport> getFailedTransactionReport();

    List<DailyTransactionVolumeReport> getDailyTransactionVolume(
            Instant from,
            Instant to
    );

    List<HighActivityAccountReport> getHighActivityAccounts(
            long threshold
    );

    List<CustomerTransactionHistoryReport> getCustomerTransactionHistory(
            Long customerId,
            Pageable pageable
    );
}