package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Customer;
import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;
import com.banking.bankingSystem.repository.AccountRepository;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SimulatorFixtureServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private SimulatorProperties properties;
    private SimulatorFixtureService fixtureService;

    @BeforeEach
    void setUp() {
        properties = new SimulatorProperties();

        fixtureService = new SimulatorFixtureService(
                userRepository,
                customerRepository,
                accountRepository,
                passwordEncoder,
                properties
        );
    }

    // ---------------------------------------------------------
    // Fixture preparation validation tests
    // ---------------------------------------------------------

    @Test
    void prepareFixtures_shouldRejectZeroAccountCount() {
        properties.setFixtureAccountCount(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );

        verifyNoInteractions(
                userRepository,
                customerRepository,
                accountRepository,
                passwordEncoder
        );
    }

    @Test
    void prepareFixtures_shouldRejectNegativeAccountCount() {
        properties.setFixtureAccountCount(-1);

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );

        verifyNoInteractions(
                userRepository,
                customerRepository,
                accountRepository,
                passwordEncoder
        );
    }

    @Test
    void prepareFixtures_shouldRejectZeroInitialBalance() {
        properties.setInitialBalance(BigDecimal.ZERO);

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );

        verifyNoInteractions(
                userRepository,
                customerRepository,
                accountRepository,
                passwordEncoder
        );
    }

    @Test
    void prepareFixtures_shouldRejectNegativeInitialBalance() {
        properties.setInitialBalance(new BigDecimal("-100.00"));

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );

        verifyNoInteractions(
                userRepository,
                customerRepository,
                accountRepository,
                passwordEncoder
        );
    }

    @Test
    void prepareFixtures_shouldRejectBalanceWithMoreThanTwoDecimalPlaces() {
        properties.setInitialBalance(new BigDecimal("100.123"));

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );
    }

    @Test
    void prepareFixtures_shouldRejectBalanceExceedingAccountPrecision() {
        properties.setInitialBalance(
                new BigDecimal("100000000000000000.00")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.prepareFixtures()
        );
    }

    // ---------------------------------------------------------
    // Fixture reset tests
    // ---------------------------------------------------------

    @Test
    void resetFixtures_shouldResetAllValidSimulatorAccounts() {
        properties.setFixtureAccountCount(2);

        Account first = validAccount(1);
        Account second = validAccount(2);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, second));

        int resetCount = fixtureService.resetFixtures();

        assertEquals(2, resetCount);

        verify(first).setBalance(properties.getInitialBalance());
        verify(second).setBalance(properties.getInitialBalance());
    }

    @Test
    void resetFixtures_shouldRejectMissingAccountWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        // The service checks the returned list size before inspecting
        // individual account properties.
        Account first = mock(Account.class);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectWrongOwnerWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        // Wrong email causes the ownership condition to short-circuit.
        // Role, status, and account status are therefore not stubbed.
        User wrongOwner = mock(User.class);

        when(wrongOwner.getEmail())
                .thenReturn("someone.else@banking.local");

        Customer customer = mock(Customer.class);
        Account first = mock(Account.class);
        Account second = mock(Account.class);

        when(first.getAccountNumber())
                .thenReturn(accountNumber(1));
        when(first.getCustomer())
                .thenReturn(customer);
        when(customer.getUser())
                .thenReturn(wrongOwner);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, second));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
        verify(second, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectAdminOwnerWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        // Email matches, but ADMIN role rejects the owner before
        // owner status and account status are checked.
        User admin = mock(User.class);

        when(admin.getEmail())
                .thenReturn(expectedEmail(1));
        when(admin.getRole())
                .thenReturn(UserRole.ADMIN);

        Customer customer = mock(Customer.class);
        Account first = mock(Account.class);
        Account second = mock(Account.class);

        when(first.getAccountNumber())
                .thenReturn(accountNumber(1));
        when(first.getCustomer())
                .thenReturn(customer);
        when(customer.getUser())
                .thenReturn(admin);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, second));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
        verify(second, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectInactiveOwnerWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        User inactiveOwner = mock(User.class);

        when(inactiveOwner.getEmail())
                .thenReturn(expectedEmail(1));
        when(inactiveOwner.getRole())
                .thenReturn(UserRole.CUSTOMER);
        when(inactiveOwner.getStatus())
                .thenReturn(UserStatus.INACTIVE);

        Customer customer = mock(Customer.class);
        Account first = mock(Account.class);
        Account second = mock(Account.class);

        when(first.getAccountNumber())
                .thenReturn(accountNumber(1));
        when(first.getCustomer())
                .thenReturn(customer);
        when(customer.getUser())
                .thenReturn(inactiveOwner);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, second));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
        verify(second, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectInactiveAccountWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        Account first = validAccount(1, AccountStatus.INACTIVE);
        Account second = mock(Account.class);

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, second));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
        verify(second, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectDuplicateAccountWithoutChangingBalances() {
        properties.setFixtureAccountCount(2);

        Account first = mock(Account.class);
        Account duplicate = mock(Account.class);

        when(first.getAccountNumber())
                .thenReturn(accountNumber(1));
        when(duplicate.getAccountNumber())
                .thenReturn(accountNumber(1));

        when(accountRepository.findByAccountNumberIn(anyList()))
                .thenReturn(List.of(first, duplicate));

        assertThrows(
                IllegalStateException.class,
                () -> fixtureService.resetFixtures()
        );

        verify(first, never()).setBalance(any());
        verify(duplicate, never()).setBalance(any());
    }

    @Test
    void resetFixtures_shouldRejectZeroAccountCount() {
        properties.setFixtureAccountCount(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> fixtureService.resetFixtures()
        );

        verifyNoInteractions(accountRepository);
    }

    // ---------------------------------------------------------
    // Test helpers
    // ---------------------------------------------------------

    private Account validAccount(int sequence) {
        return validAccount(sequence, AccountStatus.ACTIVE);
    }

    private Account validAccount(
            int sequence,
            AccountStatus accountStatus) {

        User owner = validUser(
                expectedEmail(sequence),
                UserRole.CUSTOMER,
                UserStatus.ACTIVE
        );

        Customer customer = mock(Customer.class);
        Account account = mock(Account.class);

        when(account.getAccountNumber())
                .thenReturn(accountNumber(sequence));

        when(account.getCustomer())
                .thenReturn(customer);

        when(customer.getUser())
                .thenReturn(owner);

        when(account.getStatus())
                .thenReturn(accountStatus);

        return account;
    }

    private User validUser(
            String email,
            UserRole role,
            UserStatus status) {

        User user = mock(User.class);

        when(user.getEmail()).thenReturn(email);
        when(user.getRole()).thenReturn(role);
        when(user.getStatus()).thenReturn(status);

        return user;
    }

    private String accountNumber(int sequence) {
        return "SIM" + String.format(Locale.ROOT, "%017d", sequence);
    }

    private String expectedEmail(int sequence) {
        return "simulator.customer."
                + String.format(Locale.ROOT, "%06d", sequence)
                + "@banking.local";
    }
}