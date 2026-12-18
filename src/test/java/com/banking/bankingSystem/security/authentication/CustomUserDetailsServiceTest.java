package com.banking.bankingSystem.security.authentication;

import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;
import com.banking.bankingSystem.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {

    private UserRepository userRepository;
    private CustomUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);

        userDetailsService =
                new CustomUserDetailsService(userRepository);
    }

    @Test
    void loadUserByUsername_shouldReturnCustomUserDetails() {

        User user = createActiveCustomer();

        when(userRepository.findByEmail("customer@bank.com"))
                .thenReturn(Optional.of(user));

        UserDetails result =
                userDetailsService.loadUserByUsername(
                        "customer@bank.com"
                );

        assertThat(result)
                .isInstanceOf(CustomUserDetails.class);

        assertThat(result.getUsername())
                .isEqualTo("customer@bank.com");

        assertThat(result.getPassword())
                .isEqualTo("encoded-password");

        assertThat(result.isEnabled()).isTrue();

        verify(userRepository)
                .findByEmail("customer@bank.com");
    }

    @Test
    void loadUserByUsername_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findByEmail("missing@bank.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                userDetailsService.loadUserByUsername(
                        "missing@bank.com"
                )
        )
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("missing@bank.com");

        verify(userRepository)
                .findByEmail("missing@bank.com");
    }

    @Test
    void loadUserByUsername_shouldReturnDisabledDetailsForInactiveUser() {

        User user = createActiveCustomer();
        user.setStatus(UserStatus.INACTIVE);

        when(userRepository.findByEmail("customer@bank.com"))
                .thenReturn(Optional.of(user));

        UserDetails result =
                userDetailsService.loadUserByUsername(
                        "customer@bank.com"
                );

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.isAccountNonLocked()).isTrue();
    }

    @Test
    void loadUserByUsername_shouldReturnLockedDetailsForBlockedUser() {

        User user = createActiveCustomer();
        user.setStatus(UserStatus.BLOCKED);

        when(userRepository.findByEmail("customer@bank.com"))
                .thenReturn(Optional.of(user));

        UserDetails result =
                userDetailsService.loadUserByUsername(
                        "customer@bank.com"
                );

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.isAccountNonLocked()).isFalse();
    }

    private User createActiveCustomer() {

        User user = new User();
        user.setEmail("customer@bank.com");
        user.setPasswordHash("encoded-password");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        return user;
    }
}