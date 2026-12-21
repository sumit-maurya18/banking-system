
package com.banking.bankingSystem.controller.admin;

import com.banking.bankingSystem.dto.reporting.*;
import com.banking.bankingSystem.service.reporting.TransactionReportingService;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/reports")
public class AdminReportingController {

    private final TransactionReportingService reportingService;

    public AdminReportingController(
            TransactionReportingService reportingService) {
        this.reportingService = reportingService;
    }

    // Report 1: Top 10 accounts by transaction volume
    @GetMapping("/top-accounts")
    public ResponseEntity<List<TopAccountReport>> getTopAccounts() {
        return ResponseEntity.ok(reportingService.getTopAccounts());
    }

    // Report 2: Failed transactions grouped by reason
    @GetMapping("/failed-transactions")
    public ResponseEntity<List<FailedTransactionReport>>
    getFailedTransactionReport() {
        return ResponseEntity.ok(
                reportingService.getFailedTransactionReport());
    }

    // Report 3: Daily transaction amount by transaction type
    @GetMapping("/daily-volume")
    public ResponseEntity<List<DailyTransactionVolumeReport>>
    getDailyTransactionVolume(
            @RequestParam Instant from,
            @RequestParam Instant to) {
        try {
            return ResponseEntity.ok(
                    reportingService.getDailyTransactionVolume(from, to));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    // Report 4: Accounts with more than N transactions
    @GetMapping("/high-activity-accounts")
    public ResponseEntity<List<HighActivityAccountReport>>
    getHighActivityAccounts(
            @RequestParam(defaultValue = "10") long threshold) {
        try {
            return ResponseEntity.ok(
                    reportingService.getHighActivityAccounts(threshold));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }

    // Report 5: Paginated transaction history for a customer
    @GetMapping("/customers/{customerId}/transactions")
    public ResponseEntity<List<CustomerTransactionHistoryReport>>
    getCustomerTransactionHistory(
            @PathVariable Long customerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100.");
        }

        try {
            Pageable pageable = PageRequest.of(page, size);

            return ResponseEntity.ok(
                    reportingService.getCustomerTransactionHistory(
                            customerId, pageable));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }
}