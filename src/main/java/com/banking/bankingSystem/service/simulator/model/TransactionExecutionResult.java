package com.banking.bankingSystem.service.simulator.model;

import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;

import java.time.Instant;

public record TransactionExecutionResult(

        String idempotencyKey,

        TransactionType transactionType,

        SimulationOutcome outcome,

        String transactionId,

        TransactionStatus transactionStatus,

        long latencyNanos,

        String errorType,

        String errorMessage,

        Instant completedAt

) {
}