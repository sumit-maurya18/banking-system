
package com.banking.bankingSystem.service.simulator.model;

import java.time.Instant;

public record SimulationReport(

        Instant startedAt,
        Instant completedAt,

        long totalTransactions,
        long successfulTransactions,
        long businessRejectedTransactions,
        long processingFailedTransactions,
        long executorRejectedTransactions,
        long exceptionalTransactions,

        long totalDurationMillis,

        double transactionsPerSecond,

        double averageLatencyMillis,
        double minimumLatencyMillis,
        double maximumLatencyMillis,
        double p95LatencyMillis,
        double p99LatencyMillis

) {}