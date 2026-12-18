package com.banking.bankingSystem.service.simulator.model;

import com.banking.bankingSystem.enums.TransactionType;
import java.math.BigDecimal;

public record SimulatedTransactionRequest(
        String idempotencyKey,
        TransactionType transactionType,
        Long sourceAccountId,
        Long destinationAccountId,
        BigDecimal amount
) {
}