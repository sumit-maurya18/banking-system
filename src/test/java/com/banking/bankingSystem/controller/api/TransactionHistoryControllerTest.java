package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.response.TransactionResponse;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.exceptions.AccountOwnershipException;
import com.banking.bankingSystem.exceptions.TransactionNotFoundException;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;
import com.banking.bankingSystem.service.TransactionQueryService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionHistoryControllerTest {

    private static final Long USER_ID = 1L;
    private static final Long ACCOUNT_ID = 100L;
    private static final Long SOURCE_ACCOUNT_ID = 100L;
    private static final Long DESTINATION_ACCOUNT_ID = 200L;
    private static final String TRANSACTION_ID = "TXN-12345";

    @Mock
    private TransactionQueryService transactionQueryService;

    @Mock
    private AccountService accountService;

    @Mock
    private CustomUserDetails currentUser;

    @InjectMocks
    private TransactionHistoryController transactionHistoryController;

    @Test
    void getAccountTransactionHistory_shouldReturnTransactionsForOwnedAccount() {

        TransactionResponse transaction = createTransactionResponse(
                TRANSACTION_ID,
                SOURCE_ACCOUNT_ID,
                null
        );

        when(currentUser.getUserId()).thenReturn(USER_ID);

        when(transactionQueryService.getAccountTransactionHistory(ACCOUNT_ID))
                .thenReturn(List.of(transaction));

        ResponseEntity<List<TransactionResponse>> response =
                transactionHistoryController.getAccountTransactionHistory(
                        ACCOUNT_ID,
                        currentUser
                );

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals(TRANSACTION_ID, response.getBody().get(0).transactionId());

        verify(accountService).validateAccountOwnership(ACCOUNT_ID, USER_ID);
        verify(transactionQueryService).getAccountTransactionHistory(ACCOUNT_ID);
    }

    @Test
    void getAccountTransactionHistory_shouldRejectUnownedAccount() {

        when(currentUser.getUserId()).thenReturn(USER_ID);

        AccountOwnershipException exception =
                mock(AccountOwnershipException.class);

        doThrow(exception)
                .when(accountService)
                .validateAccountOwnership(ACCOUNT_ID, USER_ID);

        assertThrows(
                AccountOwnershipException.class,
                () -> transactionHistoryController.getAccountTransactionHistory(
                        ACCOUNT_ID,
                        currentUser
                )
        );

        verify(accountService).validateAccountOwnership(ACCOUNT_ID, USER_ID);

        verify(transactionQueryService, never())
                .getAccountTransactionHistory(anyLong());
    }

    @Test
    void getTransactionById_shouldAllowDestinationAccountOwner() {

        TransactionResponse transaction = createTransactionResponse(
                TRANSACTION_ID,
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID
        );

        when(currentUser.getUserId()).thenReturn(USER_ID);

        when(transactionQueryService.getTransactionByTransactionId(TRANSACTION_ID))
                .thenReturn(transaction);

        AccountOwnershipException ownershipException =
                mock(AccountOwnershipException.class);

        doThrow(ownershipException)
                .when(accountService)
                .validateAccountOwnership(SOURCE_ACCOUNT_ID, USER_ID);

        ResponseEntity<TransactionResponse> response =
                transactionHistoryController.getTransactionById(
                        TRANSACTION_ID,
                        currentUser
                );

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(TRANSACTION_ID, response.getBody().transactionId());

        verify(accountService).validateAccountOwnership(
                SOURCE_ACCOUNT_ID,
                USER_ID
        );

        verify(accountService).validateAccountOwnership(
                DESTINATION_ACCOUNT_ID,
                USER_ID
        );
    }

    @Test
    void getTransactionById_shouldRejectUserWhoOwnsNeitherAccount() {

        TransactionResponse transaction = createTransactionResponse(
                TRANSACTION_ID,
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID
        );

        when(currentUser.getUserId()).thenReturn(USER_ID);

        when(transactionQueryService.getTransactionByTransactionId(TRANSACTION_ID))
                .thenReturn(transaction);

        AccountOwnershipException ownershipException =
                mock(AccountOwnershipException.class);

        doThrow(ownershipException)
                .when(accountService)
                .validateAccountOwnership(anyLong(), eq(USER_ID));

        assertThrows(
                AccountOwnershipException.class,
                () -> transactionHistoryController.getTransactionById(
                        TRANSACTION_ID,
                        currentUser
                )
        );

        verify(transactionQueryService)
                .getTransactionByTransactionId(TRANSACTION_ID);

        verify(accountService, times(2))
                .validateAccountOwnership(SOURCE_ACCOUNT_ID, USER_ID);

        verify(accountService)
                .validateAccountOwnership(DESTINATION_ACCOUNT_ID, USER_ID);
    }

    @Test
    void getTransactionById_shouldPropagateWhenTransactionDoesNotExist() {

        TransactionNotFoundException exception =
                mock(TransactionNotFoundException.class);

        when(transactionQueryService.getTransactionByTransactionId(TRANSACTION_ID))
                .thenThrow(exception);

        assertSame(
                exception,
                assertThrows(
                        TransactionNotFoundException.class,
                        () -> transactionHistoryController.getTransactionById(
                                TRANSACTION_ID,
                                currentUser
                        )
                )
        );

        verifyNoInteractions(accountService);
    }

    private TransactionResponse createTransactionResponse(
            String transactionId,
            Long sourceAccountId,
            Long destinationAccountId
    ) {
        return new TransactionResponse(
                transactionId,
                TransactionType.TRANSFER,
                new BigDecimal("500.00"),
                TransactionStatus.SUCCESS,
                sourceAccountId,
                destinationAccountId,
                Instant.now(),
                Instant.now()
        );
    }
}