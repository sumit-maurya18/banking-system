package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.entity.IdempotencyRecord;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;
import com.banking.bankingSystem.service.TransactionService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class IdempotentTransactionProcessor {

    private final TransactionService transactionService;
    private final IdempotencyRecordRepository idempotencyRecordRepository;

    public IdempotentTransactionProcessor(
            TransactionService transactionService,
            IdempotencyRecordRepository idempotencyRecordRepository
    ) {
        this.transactionService = transactionService;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
    }

    @Transactional
    public Transaction processDeposit(
            String idempotencyKey,
            String requestHash,
            Long accountId,
            BigDecimal amount
    ) {

        Transaction transaction =
                transactionService.deposit(accountId, amount);

        saveIdempotencyRecord(
                idempotencyKey,
                requestHash,
                transaction
        );

        return transaction;
    }

    @Transactional
    public Transaction processWithdrawal(
            String idempotencyKey,
            String requestHash,
            Long accountId,
            BigDecimal amount
    ) {

        Transaction transaction =
                transactionService.withdraw(accountId, amount);

        saveIdempotencyRecord(
                idempotencyKey,
                requestHash,
                transaction
        );

        return transaction;
    }

    @Transactional
    public Transaction processTransfer(
            String idempotencyKey,
            String requestHash,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {

        Transaction transaction =
                transactionService.transfer(
                        sourceAccountId,
                        destinationAccountId,
                        amount
                );

        saveIdempotencyRecord(
                idempotencyKey,
                requestHash,
                transaction
        );

        return transaction;
    }

    private void saveIdempotencyRecord(
            String idempotencyKey,
            String requestHash,
            Transaction transaction
    ) {

        IdempotencyRecord record = new IdempotencyRecord(
                idempotencyKey,
                requestHash,
                transaction
        );

        idempotencyRecordRepository.saveAndFlush(record);
    }
}