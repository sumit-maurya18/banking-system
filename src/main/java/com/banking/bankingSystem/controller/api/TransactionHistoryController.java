package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.response.TransactionResponse;
import com.banking.bankingSystem.exceptions.AccountOwnershipException;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;
import com.banking.bankingSystem.service.TransactionQueryService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class TransactionHistoryController {

    private final TransactionQueryService transactionQueryService;
    private final AccountService accountService;

    public TransactionHistoryController(
            TransactionQueryService transactionQueryService,
            AccountService accountService
    ) {
        this.transactionQueryService = transactionQueryService;
        this.accountService = accountService;
    }

    // Retrieve transaction history for an owned account
    @GetMapping("/accounts/{accountId}/transactions")
    public ResponseEntity<List<TransactionResponse>> getAccountTransactionHistory(
            @PathVariable Long accountId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {

        accountService.validateAccountOwnership(
                accountId,
                currentUser.getUserId()
        );

        List<TransactionResponse> transactions =
                transactionQueryService.getAccountTransactionHistory(accountId);

        return ResponseEntity.ok(transactions);
    }

    // Retrieve an individual transaction
    @GetMapping("/transactions/{transactionId}")
    public ResponseEntity<TransactionResponse> getTransactionById(
            @PathVariable String transactionId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {

        TransactionResponse transaction =
                transactionQueryService.getTransactionByTransactionId(transactionId);

        validateTransactionOwnership(
                transaction,
                currentUser.getUserId()
        );

        return ResponseEntity.ok(transaction);
    }

    // A customer may view a transaction if they own either associated account.
    private void validateTransactionOwnership(
            TransactionResponse transaction,
            Long userId
    ) {

        Long sourceAccountId = transaction.sourceAccountId();
        Long destinationAccountId = transaction.destinationAccountId();

        if (isAccountOwnedByUser(sourceAccountId, userId)
                || isAccountOwnedByUser(destinationAccountId, userId)) {
            return;
        }

        // Trigger the existing ownership exception and its HTTP 403 mapping.
        Long accountId = sourceAccountId != null
                ? sourceAccountId
                : destinationAccountId;

        if (accountId == null) {
            throw new IllegalStateException(
                    "Transaction has no associated account."
            );
        }

        accountService.validateAccountOwnership(accountId, userId);
    }

    private boolean isAccountOwnedByUser(Long accountId, Long userId) {

        if (accountId == null) {
            return false;
        }

        try {
            accountService.validateAccountOwnership(accountId, userId);
            return true;
        } catch (AccountOwnershipException ex) {
            return false;
        }
    }
}