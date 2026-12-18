package com.banking.bankingSystem.service.implementation;

import com.banking.bankingSystem.dto.response.TransactionResponse;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.exceptions.TransactionNotFoundException;
import com.banking.bankingSystem.repository.TransactionRepository;
import com.banking.bankingSystem.service.TransactionQueryService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class TransactionQueryServiceImplementation
        implements TransactionQueryService {

    private final TransactionRepository transactionRepository;

    // Constructor injection
    public TransactionQueryServiceImplementation(
            TransactionRepository transactionRepository
    ) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public List<TransactionResponse> getAccountTransactionHistory(
            Long accountId
    ) {

        List<Transaction> transactions =
                transactionRepository
                        .findBySourceAccount_AccountIdOrDestinationAccount_AccountIdOrderByCreatedAtDesc(
                                accountId,
                                accountId
                        );

        return transactions.stream()
                .map(TransactionResponse::from)
                .toList();
    }

    @Override
    public TransactionResponse getTransactionByTransactionId(
            String transactionId
    ) {

        Transaction transaction = transactionRepository
                .findByTransactionId(transactionId)
                .orElseThrow(() ->
                        new TransactionNotFoundException(transactionId)
                );

        return TransactionResponse.from(transaction);
    }
}