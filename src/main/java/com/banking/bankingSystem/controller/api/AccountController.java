package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.response.AccountResponse;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(
            @PathVariable Long accountId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        accountService.validateAccountOwnership(
                accountId,
                currentUser.getUserId()
        );

        Account account = accountService.getAccountById(accountId);

        return ResponseEntity.ok(AccountResponse.from(account));
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> getCustomerAccounts(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        Long userId = currentUser.getUserId();

        List<AccountResponse> accounts = accountService
                .getAccountsByUserId(userId)
                .stream()
                .map(AccountResponse::from)
                .toList();

        return ResponseEntity.ok(accounts);
    }
}