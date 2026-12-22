package com.banking.bankingSystem.service.simulator.model;

import java.math.BigDecimal;
import java.time.Instant;

public record SimulationRunSnapshot(
        String runId,
        SimulationRunStatus status,
        int requestedTransactions,
        Instant startedAt,
        Instant completedAt,
        SimulationReport report,
        String errorMessage,
        SimulationExecutorConfiguration executorConfiguration,
        Integer fixtureAccountCount,
        BigDecimal initialBalance
) {

    // Backward-compatible constructor for existing code and tests.
    public SimulationRunSnapshot(
            String runId,
            SimulationRunStatus status,
            int requestedTransactions,
            Instant startedAt,
            Instant completedAt,
            SimulationReport report,
            String errorMessage,
            SimulationExecutorConfiguration executorConfiguration
    ) {
        this(
                runId,
                status,
                requestedTransactions,
                startedAt,
                completedAt,
                report,
                errorMessage,
                executorConfiguration,
                null,
                null
        );
    }
}