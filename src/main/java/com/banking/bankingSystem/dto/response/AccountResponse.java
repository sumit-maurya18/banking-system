package com.banking.bankingSystem.dto.response;

import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(

        Long accountId,
        String accountNumber,
        AccountType accountType,
        BigDecimal balance,
        AccountStatus status,
        Instant createdAt,
        Instant updatedAt

) {

    public static AccountResponse from(Account account) {

        return new AccountResponse(
                account.getAccountId(),
                account.getAccountNumber(),
                account.getAccountType(),
                account.getBalance(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}