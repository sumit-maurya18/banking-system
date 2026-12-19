package com.banking.bankingSystem.service.simulator.model;

import java.time.Instant;

public record SimulationRunSnapshot(
        String runId,
        SimulationRunStatus status,
        int requestedTransactions,
        Instant startedAt,
        Instant completedAt,
        SimulationReport report,
        String errorMessage,
        SimulationExecutorConfiguration executorConfiguration
) {
}