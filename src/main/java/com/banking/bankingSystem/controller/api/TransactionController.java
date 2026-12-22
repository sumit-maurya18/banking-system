package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.request.DepositRequest;
import com.banking.bankingSystem.dto.request.TransferRequest;
import com.banking.bankingSystem.dto.request.WithdrawalRequest;
import com.banking.bankingSystem.dto.response.TransactionResponse;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;
import com.banking.bankingSystem.service.TransactionProcessingService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionProcessingService transactionProcessingService;
    private final AccountService accountService;

    public TransactionController(
            TransactionProcessingService transactionProcessingService,
            AccountService accountService) {

        this.transactionProcessingService = transactionProcessingService;
        this.accountService = accountService;
    }

    @PostMapping("/deposit")
    public CompletableFuture<ResponseEntity<TransactionResponse>> deposit(
            @Valid @RequestBody DepositRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        accountService.validateAccountOwnership(
                request.accountId(),
                currentUser.getUserId()
        );

        return transactionProcessingService
                .depositAsync(
                        idempotencyKey,
                        request.accountId(),
                        request.amount()
                )
                .thenApply(transaction ->
                        ResponseEntity.ok(
                                TransactionResponse.from(transaction)
                        )
                );
    }

    @PostMapping("/withdraw")
    public CompletableFuture<ResponseEntity<TransactionResponse>> withdraw(
            @Valid @RequestBody WithdrawalRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        accountService.validateAccountOwnership(
                request.accountId(),
                currentUser.getUserId()
        );

        return transactionProcessingService
                .withdrawAsync(
                        idempotencyKey,
                        request.accountId(),
                        request.amount()
                )
                .thenApply(transaction ->
                        ResponseEntity.ok(
                                TransactionResponse.from(transaction)
                        )
                );
    }


    @PostMapping("/transfer")
    public CompletableFuture<ResponseEntity<TransactionResponse>> transfer(
            @Valid @RequestBody TransferRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        accountService.validateAccountOwnership(
                request.sourceAccountId(),
                currentUser.getUserId()
        );

        var destinationAccount = accountService.getAccountByAccountNumber(
                request.destinationAccountNumber().trim()
        );

        accountService.validateAccountActive(destinationAccount);

        return transactionProcessingService
                .transferAsync(
                        idempotencyKey,
                        request.sourceAccountId(),
                        destinationAccount.getAccountId(),
                        request.amount()
                )
                .thenApply(transaction ->
                        ResponseEntity.ok(
                                TransactionResponse.from(transaction)
                        )
                );
    }
}