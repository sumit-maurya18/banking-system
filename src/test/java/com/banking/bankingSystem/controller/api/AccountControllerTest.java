package com.banking.bankingSystem.controller.api;

import com.banking.bankingSystem.dto.response.AccountResponse;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.AccountType;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.AccountService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AccountControllerTest {

    private AccountService accountService;
    private AccountController accountController;

    private CustomUserDetails currentUser;

    @BeforeEach
    void setUp() {
        accountService = mock(AccountService.class);
        accountController = new AccountController(accountService);

        User user = mock(User.class);

        when(user.getUserId()).thenReturn(101L);
        when(user.getEmail()).thenReturn("customer@example.com");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getRole()).thenReturn(UserRole.CUSTOMER);
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        currentUser = new CustomUserDetails(user);
    }

    @Test
    void getAccount_shouldReturnOwnedAccount() {
        Account account = createAccount(1L);

        when(accountService.getAccountById(1L))
                .thenReturn(account);

        var response = accountController.getAccount(1L, currentUser);

        verify(accountService).validateAccountOwnership(1L, 101L);
        verify(accountService).getAccountById(1L);

        assertThat(response.getStatusCode().value()).isEqualTo(200);

        AccountResponse body = response.getBody();

        assertThat(body).isNotNull();
        assertThat(body.accountId()).isEqualTo(1L);
        assertThat(body.accountNumber()).isEqualTo("ACC100001");
        assertThat(body.balance()).isEqualByComparingTo("5000.00");
        assertThat(body.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void getAccount_shouldCheckOwnershipBeforeRetrievingAccount() {
        Account account = createAccount(1L);

        when(accountService.getAccountById(1L))
                .thenReturn(account);

        accountController.getAccount(1L, currentUser);

        var inOrder = inOrder(accountService);

        inOrder.verify(accountService)
                .validateAccountOwnership(1L, 101L);

        inOrder.verify(accountService)
                .getAccountById(1L);
    }

    @Test
    void getAccount_whenOwnershipValidationFails_shouldNotRetrieveAccount() {
        doThrow(new RuntimeException("Ownership validation failed"))
                .when(accountService)
                .validateAccountOwnership(1L, 101L);

        assertThrows(
                RuntimeException.class,
                () -> accountController.getAccount(1L, currentUser)
        );

        verify(accountService).validateAccountOwnership(1L, 101L);
        verify(accountService, never()).getAccountById(anyLong());
    }

    @Test
    void getCustomerAccounts_shouldReturnOnlyAuthenticatedUsersAccounts() {
        Account firstAccount = createAccount(1L);
        Account secondAccount = createAccount(2L);

        when(accountService.getAccountsByUserId(101L))
                .thenReturn(List.of(firstAccount, secondAccount));

        var response = accountController.getCustomerAccounts(currentUser);

        verify(accountService).getAccountsByUserId(101L);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).hasSize(2);

        assertThat(response.getBody())
                .extracting(AccountResponse::accountId)
                .containsExactly(1L, 2L);
    }

    @Test
    void getCustomerAccounts_whenNoAccountsExist_shouldReturnEmptyList() {
        when(accountService.getAccountsByUserId(101L))
                .thenReturn(List.of());

        var response = accountController.getCustomerAccounts(currentUser);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isEmpty();

        verify(accountService).getAccountsByUserId(101L);
    }

    private Account createAccount(Long accountId) {
        Account account = mock(Account.class);

        when(account.getAccountId()).thenReturn(accountId);
        when(account.getAccountNumber()).thenReturn(
                accountId == 1L ? "ACC100001" : "ACC100002"
        );
        when(account.getAccountType()).thenReturn(AccountType.SAVINGS);
        when(account.getBalance()).thenReturn(new BigDecimal("5000.00"));
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(account.getCreatedAt())
                .thenReturn(Instant.parse("2026-12-01T10:00:00Z"));
        when(account.getUpdatedAt())
                .thenReturn(Instant.parse("2026-12-01T10:00:00Z"));

        return account;
    }
}