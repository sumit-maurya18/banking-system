package com.banking.bankingSystem.service.idempotency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class RequestHashServiceTest {

    private RequestHashService requestHashService;

    @BeforeEach
    void setUp() {
        requestHashService = new RequestHashService();
    }

    @Test
    void sameDepositRequest_shouldGenerateSameHash() {
        String firstHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        String secondHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        assertEquals(firstHash, secondHash);
    }

    @Test
    void equivalentAmounts_shouldGenerateSameHash() {
        String firstHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.0")
        );

        String secondHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        assertEquals(firstHash, secondHash);
    }

    @Test
    void differentAmounts_shouldGenerateDifferentHashes() {
        String firstHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        String secondHash = requestHashService.hashDeposit(
                1L, new BigDecimal("200.00")
        );

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void differentAccountIds_shouldGenerateDifferentHashes() {
        String firstHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        String secondHash = requestHashService.hashDeposit(
                2L, new BigDecimal("100.00")
        );

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void differentTransactionTypes_shouldGenerateDifferentHashes() {
        String depositHash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        String withdrawalHash = requestHashService.hashWithdrawal(
                1L, new BigDecimal("100.00")
        );

        assertNotEquals(depositHash, withdrawalHash);
    }

    @Test
    void differentTransferDestination_shouldGenerateDifferentHashes() {
        String firstHash = requestHashService.hashTransfer(
                1L, 2L, new BigDecimal("100.00")
        );

        String secondHash = requestHashService.hashTransfer(
                1L, 3L, new BigDecimal("100.00")
        );

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void differentTransferSource_shouldGenerateDifferentHashes() {
        String firstHash = requestHashService.hashTransfer(
                1L, 3L, new BigDecimal("100.00")
        );

        String secondHash = requestHashService.hashTransfer(
                2L, 3L, new BigDecimal("100.00")
        );

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void hash_shouldContainExactly64HexadecimalCharacters() {
        String hash = requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        );

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }
}
