package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.exceptions.InvalidIdempotencyKeyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyKeyValidatorTest {

    private IdempotencyKeyValidator validator;

    @BeforeEach
    void setUp() {
        validator = new IdempotencyKeyValidator();
    }

    @Test
    void validKey_shouldReturnSameKey() {
        String key = "deposit-request-123";

        assertEquals(key, validator.validate(key));
    }

    @Test
    void nullKey_shouldThrowException() {
        assertThrows(
                InvalidIdempotencyKeyException.class,
                () -> validator.validate(null)
        );
    }

    @Test
    void blankKey_shouldThrowException() {
        assertThrows(
                InvalidIdempotencyKeyException.class,
                () -> validator.validate("   ")
        );
    }

    @Test
    void keyExceeding100Characters_shouldThrowException() {
        String key = "a".repeat(101);

        assertThrows(
                InvalidIdempotencyKeyException.class,
                () -> validator.validate(key)
        );
    }

    @Test
    void keyWithExactly100Characters_shouldBeAccepted() {
        String key = "a".repeat(100);

        assertEquals(key, validator.validate(key));
    }

    @Test
    void keyWithLeadingWhitespace_shouldThrowException() {
        assertThrows(
                InvalidIdempotencyKeyException.class,
                () -> validator.validate(" key-123")
        );
    }

    @Test
    void keyWithTrailingWhitespace_shouldThrowException() {
        assertThrows(
                InvalidIdempotencyKeyException.class,
                () -> validator.validate("key-123 ")
        );
    }
}