package com.banking.bankingSystem.security.authentication;

import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CustomUserDetailsTest {

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("customer@bank.com");
        user.setPasswordHash("$2a$12$encodedPassword");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
    }

    @Test
    void getUsername_shouldReturnUserEmail() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.getUsername())
                .isEqualTo("customer@bank.com");
    }

    @Test
    void getPassword_shouldReturnStoredPasswordHash() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.getPassword())
                .isEqualTo("$2a$12$encodedPassword");
    }

    @Test
    void getAuthorities_shouldReturnCustomerRole() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.getAuthorities())
                .extracting(authority -> authority.getAuthority())
                .containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void getAuthorities_shouldReturnAdminRole() {

        user.setRole(UserRole.ADMIN);

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.getAuthorities())
                .extracting(authority -> authority.getAuthority())
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void isEnabled_shouldReturnTrueForActiveUser() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isEnabled()).isTrue();
    }

    @Test
    void isEnabled_shouldReturnFalseForInactiveUser() {

        user.setStatus(UserStatus.INACTIVE);

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isEnabled()).isFalse();
    }

    @Test
    void isEnabled_shouldReturnFalseForBlockedUser() {

        user.setStatus(UserStatus.BLOCKED);

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isEnabled()).isFalse();
    }

    @Test
    void isAccountNonLocked_shouldReturnFalseForBlockedUser() {

        user.setStatus(UserStatus.BLOCKED);

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isAccountNonLocked()).isFalse();
    }

    @Test
    void isAccountNonLocked_shouldReturnTrueForInactiveUser() {

        user.setStatus(UserStatus.INACTIVE);

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isAccountNonLocked()).isTrue();
    }

    @Test
    void isAccountNonExpired_shouldAlwaysReturnTrue() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isAccountNonExpired()).isTrue();
    }

    @Test
    void isCredentialsNonExpired_shouldAlwaysReturnTrue() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.isCredentialsNonExpired()).isTrue();
    }

    @Test
    void getDomainUser_shouldReturnOriginalUserEntity() {

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        assertThat(userDetails.getDomainUser())
                .isSameAs(user);
    }
}