package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.request.DepositRequest;
import com.banking.bankingSystem.dto.request.TransferRequest;
import com.banking.bankingSystem.dto.request.WithdrawalRequest;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;
import com.banking.bankingSystem.service.TransactionProcessingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TransactionControllerTest {

    private TransactionProcessingService transactionProcessingService;
    private AccountService accountService;
    private TransactionController transactionController;

    private CustomUserDetails currentUser;

    private static final String IDEMPOTENCY_KEY =
            "test-idempotency-key-001";

    private static final String DESTINATION_ACCOUNT_NUMBER =
            "2000000000000002";

    @BeforeEach
    void setUp() {
        transactionProcessingService =
                mock(TransactionProcessingService.class);

        accountService = mock(AccountService.class);

        transactionController = new TransactionController(
                transactionProcessingService,
                accountService
        );

        User user = mock(User.class);

        when(user.getUserId()).thenReturn(101L);
        when(user.getEmail()).thenReturn("customer@example.com");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getRole()).thenReturn(UserRole.CUSTOMER);
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        currentUser = new CustomUserDetails(user);
    }

    @Test
    void deposit_shouldValidateOwnershipAndProcessTransaction() {
        DepositRequest request = new DepositRequest(
                1L, new BigDecimal("500.00")
        );

        Transaction transaction = createTransaction(
                TransactionType.DEPOSIT,
                1L,
                null
        );

        when(transactionProcessingService.depositAsync(
                IDEMPOTENCY_KEY,
                1L,
                new BigDecimal("500.00")
        )).thenReturn(CompletableFuture.completedFuture(transaction));

        var response = transactionController.deposit(
                request,
                IDEMPOTENCY_KEY,
                currentUser
        ).join();

        verify(accountService).validateAccountOwnership(1L, 101L);

        verify(transactionProcessingService).depositAsync(
                IDEMPOTENCY_KEY,
                1L,
                new BigDecimal("500.00")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().transactionType())
                .isEqualTo(TransactionType.DEPOSIT);
    }

    @Test
    void withdraw_shouldValidateOwnershipAndProcessTransaction() {
        WithdrawalRequest request = new WithdrawalRequest(
                1L, new BigDecimal("200.00")
        );

        Transaction transaction = createTransaction(
                TransactionType.WITHDRAWAL,
                1L,
                null
        );

        when(transactionProcessingService.withdrawAsync(
                IDEMPOTENCY_KEY,
                1L,
                new BigDecimal("200.00")
        )).thenReturn(CompletableFuture.completedFuture(transaction));

        var response = transactionController.withdraw(
                request,
                IDEMPOTENCY_KEY,
                currentUser
        ).join();

        verify(accountService).validateAccountOwnership(1L, 101L);

        verify(transactionProcessingService).withdrawAsync(
                IDEMPOTENCY_KEY,
                1L,
                new BigDecimal("200.00")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().transactionType())
                .isEqualTo(TransactionType.WITHDRAWAL);
    }

    @Test
    void transfer_shouldValidateSourceAndProcessTransaction() {
        TransferRequest request = new TransferRequest(
                1L,
                DESTINATION_ACCOUNT_NUMBER,
                new BigDecimal("300.00")
        );

        Account destinationAccount = mock(Account.class);
        when(destinationAccount.getAccountId()).thenReturn(2L);

        when(accountService.getAccountByAccountNumber(
                DESTINATION_ACCOUNT_NUMBER
        )).thenReturn(destinationAccount);

        Transaction transaction = createTransaction(
                TransactionType.TRANSFER,
                1L,
                2L
        );

        when(transactionProcessingService.transferAsync(
                IDEMPOTENCY_KEY,
                1L,
                2L,
                new BigDecimal("300.00")
        )).thenReturn(CompletableFuture.completedFuture(transaction));

        var response = transactionController.transfer(
                request,
                IDEMPOTENCY_KEY,
                currentUser
        ).join();

        verify(accountService).validateAccountOwnership(1L, 101L);
        verify(accountService).getAccountByAccountNumber(
                DESTINATION_ACCOUNT_NUMBER
        );
        verify(accountService).validateAccountActive(destinationAccount);

        verify(accountService, never())
                .validateAccountOwnership(2L, 101L);

        verify(transactionProcessingService).transferAsync(
                IDEMPOTENCY_KEY,
                1L,
                2L,
                new BigDecimal("300.00")
        );

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().transactionType())
                .isEqualTo(TransactionType.TRANSFER);
        assertThat(response.getBody().sourceAccountId()).isEqualTo(1L);
        assertThat(response.getBody().destinationAccountId()).isEqualTo(2L);
    }

    @Test
    void transfer_whenSourceOwnershipFails_shouldNotProcessTransaction() {
        TransferRequest request = new TransferRequest(
                1L,
                DESTINATION_ACCOUNT_NUMBER,
                new BigDecimal("300.00")
        );

        doThrow(new RuntimeException("Ownership validation failed"))
                .when(accountService)
                .validateAccountOwnership(1L, 101L);

        assertThrows(
                RuntimeException.class,
                () -> transactionController.transfer(
                        request,
                        IDEMPOTENCY_KEY,
                        currentUser
                )
        );

        verify(accountService).validateAccountOwnership(1L, 101L);

        verify(accountService, never())
                .getAccountByAccountNumber(anyString());

        verifyNoInteractions(transactionProcessingService);
    }

    @Test
    void deposit_whenOwnershipFails_shouldNotProcessTransaction() {
        DepositRequest request = new DepositRequest(
                1L, new BigDecimal("500.00")
        );

        doThrow(new RuntimeException("Ownership validation failed"))
                .when(accountService)
                .validateAccountOwnership(1L, 101L);

        assertThrows(
                RuntimeException.class,
                () -> transactionController.deposit(
                        request,
                        IDEMPOTENCY_KEY,
                        currentUser
                )
        );

        verifyNoInteractions(transactionProcessingService);
    }

    private Transaction createTransaction(
            TransactionType type,
            Long sourceAccountId,
            Long destinationAccountId) {

        Transaction transaction = mock(Transaction.class);

        when(transaction.getTransactionId())
                .thenReturn("TXN-TEST-001");

        when(transaction.getTransactionType())
                .thenReturn(type);

        when(transaction.getAmount())
                .thenReturn(new BigDecimal("300.00"));

        when(transaction.getStatus())
                .thenReturn(TransactionStatus.SUCCESS);

        when(transaction.getCreatedAt())
                .thenReturn(Instant.parse("2026-12-01T10:00:00Z"));

        when(transaction.getCompletedAt())
                .thenReturn(Instant.parse("2026-12-01T10:00:01Z"));

        if (sourceAccountId != null) {
            Account source = mock(Account.class);
            when(source.getAccountId()).thenReturn(sourceAccountId);
            when(transaction.getSourceAccount()).thenReturn(source);
        }

        if (destinationAccountId != null) {
            Account destination = mock(Account.class);
            when(destination.getAccountId()).thenReturn(destinationAccountId);
            when(transaction.getDestinationAccount()).thenReturn(destination);
        }

        return transaction;
    }
}