package com.banking.bankingSystem.security.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderConfigTest {

    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new PasswordEncoderConfig().passwordEncoder();
    }

    @Test
    void passwordEncoder_shouldEncodeRawPassword() {

        String rawPassword = "Banking@123";

        String encodedPassword = passwordEncoder.encode(rawPassword);

        assertThat(encodedPassword)
                .isNotEqualTo(rawPassword)
                .isNotBlank();
    }

    @Test
    void passwordEncoder_shouldMatchCorrectPassword() {

        String rawPassword = "Banking@123";

        String encodedPassword = passwordEncoder.encode(rawPassword);

        assertThat(passwordEncoder.matches(rawPassword, encodedPassword))
                .isTrue();
    }

    @Test
    void passwordEncoder_shouldRejectIncorrectPassword() {

        String encodedPassword =
                passwordEncoder.encode("Banking@123");

        assertThat(passwordEncoder.matches(
                "WrongPassword@123",
                encodedPassword
        )).isFalse();
    }
}