package com.banking.bankingSystem.dto.response;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(

        String transactionId,
        TransactionType transactionType,
        BigDecimal amount,
        TransactionStatus status,
        Long sourceAccountId,
        Long destinationAccountId,
        Instant createdAt,
        Instant completedAt

) {

    public static TransactionResponse from(Transaction transaction) {

        return new TransactionResponse(
                transaction.getTransactionId(),
                transaction.getTransactionType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getSourceAccount() != null
                        ? transaction.getSourceAccount().getAccountId()
                        : null,
                transaction.getDestinationAccount() != null
                        ? transaction.getDestinationAccount().getAccountId()
                        : null,
                transaction.getCreatedAt(),
                transaction.getCompletedAt()
        );
    }
}