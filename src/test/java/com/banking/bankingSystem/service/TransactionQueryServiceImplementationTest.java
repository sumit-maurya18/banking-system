package com.banking.bankingSystem.service;

import com.banking.bankingSystem.dto.response.TransactionResponse;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.exceptions.TransactionNotFoundException;
import com.banking.bankingSystem.repository.TransactionRepository;
import com.banking.bankingSystem.service.implementation.TransactionQueryServiceImplementation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransactionQueryServiceImplementationTest {

    private TransactionRepository transactionRepository;
    private TransactionQueryServiceImplementation queryService;

    @BeforeEach
    void setUp() {
        transactionRepository = mock(TransactionRepository.class);

        queryService = new TransactionQueryServiceImplementation(
                transactionRepository
        );
    }

    @Test
    void getAccountTransactionHistory_shouldReturnMappedTransactions() {

        Long accountId = 101L;

        Account sourceAccount = mock(Account.class);
        Account destinationAccount = mock(Account.class);

        when(sourceAccount.getAccountId()).thenReturn(101L);
        when(destinationAccount.getAccountId()).thenReturn(202L);

        Transaction transaction = new Transaction();
        transaction.setTransactionId("TXN-001");
        transaction.setSourceAccount(sourceAccount);
        transaction.setDestinationAccount(destinationAccount);
        transaction.setTransactionType(TransactionType.TRANSFER);
        transaction.setAmount(new BigDecimal("500.00"));
        transaction.setStatus(TransactionStatus.SUCCESS);

        when(transactionRepository
                .findBySourceAccount_AccountIdOrDestinationAccount_AccountIdOrderByCreatedAtDesc(
                        accountId, accountId
                ))
                .thenReturn(List.of(transaction));

        List<TransactionResponse> result =
                queryService.getAccountTransactionHistory(accountId);

        assertEquals(1, result.size());
        assertEquals("TXN-001", result.get(0).transactionId());
        assertEquals(TransactionType.TRANSFER, result.get(0).transactionType());
        assertEquals(new BigDecimal("500.00"), result.get(0).amount());
        assertEquals(TransactionStatus.SUCCESS, result.get(0).status());
        assertEquals(101L, result.get(0).sourceAccountId());
        assertEquals(202L, result.get(0).destinationAccountId());

        verify(transactionRepository).findBySourceAccount_AccountIdOrDestinationAccount_AccountIdOrderByCreatedAtDesc(
                accountId, accountId
        );
    }

    @Test
    void getAccountTransactionHistory_shouldReturnEmptyListWhenNoTransactionsExist() {

        Long accountId = 101L;

        when(transactionRepository
                .findBySourceAccount_AccountIdOrDestinationAccount_AccountIdOrderByCreatedAtDesc(
                        accountId, accountId
                ))
                .thenReturn(List.of());

        List<TransactionResponse> result =
                queryService.getAccountTransactionHistory(accountId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getTransactionByTransactionId_shouldReturnMappedTransaction() {

        Account account = mock(Account.class);
        when(account.getAccountId()).thenReturn(101L);

        Transaction transaction = new Transaction();
        transaction.setTransactionId("TXN-002");
        transaction.setDestinationAccount(account);
        transaction.setTransactionType(TransactionType.DEPOSIT);
        transaction.setAmount(new BigDecimal("1000.00"));
        transaction.setStatus(TransactionStatus.SUCCESS);

        when(transactionRepository.findByTransactionId("TXN-002"))
                .thenReturn(Optional.of(transaction));

        TransactionResponse result =
                queryService.getTransactionByTransactionId("TXN-002");

        assertEquals("TXN-002", result.transactionId());
        assertEquals(TransactionType.DEPOSIT, result.transactionType());
        assertEquals(new BigDecimal("1000.00"), result.amount());
        assertEquals(101L, result.destinationAccountId());
        assertNull(result.sourceAccountId());
    }

    @Test
    void getTransactionByTransactionId_shouldThrowExceptionWhenTransactionDoesNotExist() {

        String transactionId = "TXN-INVALID";

        when(transactionRepository.findByTransactionId(transactionId))
                .thenReturn(Optional.empty());

        assertThrows(
                TransactionNotFoundException.class,
                () -> queryService.getTransactionByTransactionId(transactionId)
        );
    }
}