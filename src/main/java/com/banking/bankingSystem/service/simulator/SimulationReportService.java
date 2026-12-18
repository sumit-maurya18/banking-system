package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Service
public class SimulationReportService {

    public SimulationReport generateReport(
            List<TransactionExecutionResult> results,
            Instant startedAt,
            Instant completedAt) {

        if (results == null || startedAt == null || completedAt == null) {
            throw new IllegalArgumentException(
                    "Results and timestamps cannot be null."
            );
        }

        if (completedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException(
                    "Completion time cannot be before start time."
            );
        }

        long total = results.size();

        long successful = count(results, SimulationOutcome.SUCCESS);
        long businessRejected = count(results, SimulationOutcome.BUSINESS_REJECTED);
        long processingFailed = count(results, SimulationOutcome.PROCESSING_FAILED);
        long executorRejected = count(results, SimulationOutcome.EXECUTOR_REJECTED);
        long exceptional = count(results, SimulationOutcome.EXCEPTIONAL);

        long durationMillis =
                java.time.Duration.between(startedAt, completedAt).toMillis();

        double durationSeconds =
                java.time.Duration.between(startedAt, completedAt).toNanos()
                        / 1_000_000_000.0;

        double tps = durationSeconds > 0
                ? total / durationSeconds
                : 0.0;

        List<Long> latencies = results.stream()
                .map(TransactionExecutionResult::latencyNanos)
                .filter(latency -> latency >= 0)
                .sorted()
                .toList();

        double averageLatency = latencies.isEmpty()
                ? 0.0
                : latencies.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0.0) / 1_000_000.0;

        double minimumLatency = latencies.isEmpty()
                ? 0.0
                : latencies.get(0) / 1_000_000.0;

        double maximumLatency = latencies.isEmpty()
                ? 0.0
                : latencies.get(latencies.size() - 1) / 1_000_000.0;

        double p95 = percentile(latencies, 0.95);
        double p99 = percentile(latencies, 0.99);

        return new SimulationReport(
                startedAt,
                completedAt,
                total,
                successful,
                businessRejected,
                processingFailed,
                executorRejected,
                exceptional,
                durationMillis,
                tps,
                averageLatency,
                minimumLatency,
                maximumLatency,
                p95,
                p99
        );
    }

    private long count(
            List<TransactionExecutionResult> results,
            SimulationOutcome outcome) {

        return results.stream()
                .filter(result -> result.outcome() == outcome)
                .count();
    }

    private double percentile(List<Long> sortedLatencies, double percentile) {

        if (sortedLatencies.isEmpty()) {
            return 0.0;
        }

        int index = (int) Math.ceil(percentile * sortedLatencies.size()) - 1;

        return sortedLatencies.get(index) / 1_000_000.0;
    }
}