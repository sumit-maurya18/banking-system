package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SimulationReportServiceTest {

    private SimulationReportService reportService;

    private final Instant startedAt =
            Instant.parse("2026-12-18T10:00:00Z");

    private final Instant completedAt =
            Instant.parse("2026-12-18T10:00:10Z");

    @BeforeEach
    void setUp() {
        reportService = new SimulationReportService();
    }

    @Test
    void generateReport_shouldCalculateOutcomeCounts() {

        List<TransactionExecutionResult> results = List.of(
                result(SimulationOutcome.SUCCESS, 1_000_000L),
                result(SimulationOutcome.SUCCESS, 2_000_000L),
                result(SimulationOutcome.BUSINESS_REJECTED, 3_000_000L),
                result(SimulationOutcome.PROCESSING_FAILED, 4_000_000L),
                result(SimulationOutcome.EXECUTOR_REJECTED, 5_000_000L),
                result(SimulationOutcome.EXCEPTIONAL, 6_000_000L)
        );

        SimulationReport report = reportService.generateReport(
                results, startedAt, completedAt
        );

        assertEquals(6, report.totalTransactions());
        assertEquals(2, report.successfulTransactions());
        assertEquals(1, report.businessRejectedTransactions());
        assertEquals(1, report.processingFailedTransactions());
        assertEquals(1, report.executorRejectedTransactions());
        assertEquals(1, report.exceptionalTransactions());
    }

    @Test
    void generateReport_shouldCalculateThroughput() {

        List<TransactionExecutionResult> results = List.of(
                result(SimulationOutcome.SUCCESS, 1_000_000L),
                result(SimulationOutcome.SUCCESS, 2_000_000L),
                result(SimulationOutcome.SUCCESS, 3_000_000L),
                result(SimulationOutcome.EXECUTOR_REJECTED, 4_000_000L)
        );

        SimulationReport report = reportService.generateReport(
                results, startedAt, completedAt
        );

        assertEquals(10_000L, report.totalDurationMillis());
        assertEquals(0.4, report.transactionsPerSecond(), 0.0001);
    }

    @Test
    void generateReport_shouldCalculateLatencyMetrics() {

        List<TransactionExecutionResult> results = List.of(
                result(SimulationOutcome.SUCCESS, 1_000_000L),
                result(SimulationOutcome.SUCCESS, 2_000_000L),
                result(SimulationOutcome.SUCCESS, 3_000_000L),
                result(SimulationOutcome.SUCCESS, 4_000_000L),
                result(SimulationOutcome.SUCCESS, 5_000_000L)
        );

        SimulationReport report = reportService.generateReport(
                results, startedAt, completedAt
        );

        assertEquals(3.0, report.averageLatencyMillis(), 0.0001);
        assertEquals(1.0, report.minimumLatencyMillis(), 0.0001);
        assertEquals(5.0, report.maximumLatencyMillis(), 0.0001);
        assertEquals(5.0, report.p95LatencyMillis(), 0.0001);
        assertEquals(5.0, report.p99LatencyMillis(), 0.0001);
    }

    @Test
    void generateReport_shouldHandleEmptyResults() {

        SimulationReport report = reportService.generateReport(
                List.of(), startedAt, completedAt
        );

        assertEquals(0, report.totalTransactions());
        assertEquals(0.0, report.transactionsPerSecond());
        assertEquals(0.0, report.averageLatencyMillis());
        assertEquals(0.0, report.p95LatencyMillis());
    }

    @Test
    void generateReport_shouldRejectNullResults() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.generateReport(
                        null, startedAt, completedAt
                )
        );
    }

    @Test
    void generateReport_shouldRejectInvalidTimestampOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.generateReport(
                        List.of(),
                        completedAt,
                        startedAt
                )
        );
    }

    private TransactionExecutionResult result(
            SimulationOutcome outcome,
            long latencyNanos) {

        TransactionStatus status = switch (outcome) {
            case SUCCESS -> TransactionStatus.SUCCESS;
            case BUSINESS_REJECTED -> TransactionStatus.REJECTED;
            case PROCESSING_FAILED -> TransactionStatus.FAILED;
            case EXECUTOR_REJECTED, EXCEPTIONAL -> null;
        };

        return new TransactionExecutionResult(
                "SIM-TEST-" + latencyNanos,
                TransactionType.DEPOSIT,
                outcome,
                null,
                status,
                latencyNanos,
                null,
                null,
                completedAt
        );
    }
}