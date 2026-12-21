package com.banking.bankingSystem.service.implementation;

import com.banking.bankingSystem.dto.reporting.*;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.reporting.TransactionReportingRepository;
import com.banking.bankingSystem.service.reporting.TransactionReportingService;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TransactionReportingServiceImplementation
        implements TransactionReportingService {

    private static final long MAX_DATE_RANGE_DAYS = 366;
    private static final long MAX_TRANSACTION_THRESHOLD = 1_000_000_000L;

    private final TransactionReportingRepository reportingRepository;
    private final CustomerRepository customerRepository;

    public TransactionReportingServiceImplementation(
            TransactionReportingRepository reportingRepository,
            CustomerRepository customerRepository) {
        this.reportingRepository = reportingRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    public List<TopAccountReport> getTopAccounts() {
        return reportingRepository.findTop10AccountsByTransactionVolume();
    }

    @Override
    public List<FailedTransactionReport> getFailedTransactionReport() {
        return reportingRepository.findFailedTransactionsGroupedByReason();
    }

    @Override
    public List<DailyTransactionVolumeReport> getDailyTransactionVolume(
            Instant from, Instant to) {
        validateDateRange(from, to);
        return reportingRepository.findDailyTransactionVolume(from, to);
    }

    @Override
    public List<HighActivityAccountReport> getHighActivityAccounts(long threshold) {
        if (threshold < 0 || threshold > MAX_TRANSACTION_THRESHOLD) {
            throw new IllegalArgumentException(
                    "Transaction threshold must be between 0 and "
                            + MAX_TRANSACTION_THRESHOLD);
        }

        return reportingRepository.findAccountsAboveTransactionThreshold(threshold);
    }

    @Override
    public List<CustomerTransactionHistoryReport> getCustomerTransactionHistory(
            Long customerId, Pageable pageable) {

        if (customerId == null || customerId <= 0) {
            throw new IllegalArgumentException(
                    "Customer ID must be a positive number.");
        }

        if (pageable == null || pageable.isUnpaged()) {
            throw new IllegalArgumentException(
                    "A valid pagination request is required.");
        }

        if (pageable.getPageSize() > 100) {
            throw new IllegalArgumentException(
                    "Page size cannot exceed 100 records.");
        }

        if (!customerRepository.existsById(customerId)) {
            throw new IllegalArgumentException(
                    "Customer not found: " + customerId);
        }

        return reportingRepository.findCustomerTransactionHistory(
                customerId, pageable);
    }

    private void validateDateRange(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException(
                    "Both start and end dates are required.");
        }

        if (!from.isBefore(to)) {
            throw new IllegalArgumentException(
                    "Start date must be earlier than end date.");
        }

        if (Duration.between(from, to).toDays() > MAX_DATE_RANGE_DAYS) {
            throw new IllegalArgumentException(
                    "Date range cannot exceed 366 days.");
        }
    }
}